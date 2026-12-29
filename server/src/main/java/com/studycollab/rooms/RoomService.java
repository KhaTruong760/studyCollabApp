package com.studycollab.rooms;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.studycollab.common.web.ApiException;
import com.studycollab.identity.Profile;
import com.studycollab.identity.ProfileRepository;
import com.studycollab.rooms.RoomResponses.MemberDetails;
import com.studycollab.rooms.RoomResponses.RoomDetails;
import com.studycollab.rooms.RoomResponses.RoomSummary;

/**
 * Creating rooms and managing who is in them.
 *
 * Permission rules:
 * - Any member (viewer or above) can see the room and its member list.
 * - Only the owner can rename the room, add members, change roles and remove members.
 * - When the owner removes someone, the room's invite links stop working, so they can't rejoin with an old one.
 * - Any member except the owner can leave by removing themselves.
 * - Ownership can't be given away yet, so the owner can't be removed or demoted.
 * - A room has at most MAX_MEMBERS_PER_ROOM members, including the owner.
 */
@Service
public class RoomService {

	/** Must match study_rooms_name_length in V2__create_rooms_and_members.sql. */
	static final int MAX_ROOM_NAME_LENGTH = 80;

	/** Kept small for the first release; study groups are usually a handful of people. */
	public static final int MAX_MEMBERS_PER_ROOM = 10;

	private final RoomRepository roomRepository;
	private final RoomMemberRepository roomMemberRepository;
	private final RoomInviteRepository roomInviteRepository;
	private final ProfileRepository profileRepository;
	private final RoomAccessChecker roomAccessChecker;
	private final ApplicationEventPublisher eventPublisher;

	public RoomService(
			RoomRepository roomRepository,
			RoomMemberRepository roomMemberRepository,
			RoomInviteRepository roomInviteRepository,
			ProfileRepository profileRepository,
			RoomAccessChecker roomAccessChecker,
			ApplicationEventPublisher eventPublisher) {
		this.roomRepository = roomRepository;
		this.roomMemberRepository = roomMemberRepository;
		this.roomInviteRepository = roomInviteRepository;
		this.profileRepository = profileRepository;
		this.roomAccessChecker = roomAccessChecker;
		this.eventPublisher = eventPublisher;
	}

	/** Creates a room with the creator as its owner. Both rows are saved together or not at all. */
	@Transactional
	public RoomDetails createRoom(Profile creator, String requestedName) {
		String name = cleanRoomName(requestedName);

		Room room = new Room(name);
		roomRepository.save(room);

		RoomMember ownerMembership = new RoomMember(room.getId(), creator.getId(), RoomRole.OWNER);
		roomMemberRepository.save(ownerMembership);

		return buildRoomDetails(room, RoomRole.OWNER);
	}

	/** Every room the person is a member of, most recently joined first. */
	@Transactional(readOnly = true)
	public List<RoomSummary> listMyRooms(Profile me) {
		List<RoomMember> myMemberships = roomMemberRepository.findByProfileId(me.getId());
		myMemberships.sort((first, second) -> second.getJoinedAt().compareTo(first.getJoinedAt()));

		List<RoomSummary> summaries = new ArrayList<>();
		for (RoomMember membership : myMemberships) {
			Room room = findRoom(membership.getRoomId());
			summaries.add(new RoomSummary(room.getId(), room.getName(), membership.getRole()));
		}
		return summaries;
	}

	@Transactional(readOnly = true)
	public RoomDetails getRoom(UUID roomId, UUID profileId) {
		RoomMember myMembership = roomAccessChecker.requireRole(roomId, profileId, RoomRole.VIEWER);

		Room room = findRoom(roomId);
		return buildRoomDetails(room, myMembership.getRole());
	}

	@Transactional
	public RoomDetails renameRoom(UUID roomId, Profile me, String requestedName) {
		roomAccessChecker.requireRole(roomId, me.getId(), RoomRole.OWNER);
		String name = cleanRoomName(requestedName);

		Room room = findRoom(roomId);
		room.rename(name);

		return buildRoomDetails(room, RoomRole.OWNER);
	}

	/** Adds someone to the room by their handle, as an editor or a viewer. */
	@Transactional
	public MemberDetails addMember(UUID roomId, Profile me, String handle, RoomRole role) {
		roomAccessChecker.requireRole(roomId, me.getId(), RoomRole.OWNER);
		requireEditorOrViewer(role);

		if (handle == null || handle.isBlank()) {
			throw ApiException.badRequest("Enter the handle of the person to add");
		}
		// Handles are always lowercase, and people often type them with the "@" in front.
		String cleanedHandle = handle.strip().toLowerCase(Locale.ROOT);
		if (cleanedHandle.startsWith("@")) {
			cleanedHandle = cleanedHandle.substring(1);
		}

		Optional<Profile> newMemberProfile = profileRepository.findByHandle(cleanedHandle);
		if (newMemberProfile.isEmpty()) {
			throw ApiException.notFound("No user with the handle @" + cleanedHandle);
		}

		Profile profile = newMemberProfile.get();
		if (roomMemberRepository.existsByRoomIdAndProfileId(roomId, profile.getId())) {
			throw ApiException.conflict("@" + cleanedHandle + " is already in this room");
		}

		requireSpaceForOneMoreMember(roomId);

		RoomMember membership = new RoomMember(roomId, profile.getId(), role);
		roomMemberRepository.save(membership);

		return new MemberDetails(profile.getId(), profile.getHandle(), profile.getDisplayName(), role);
	}

	@Transactional
	public MemberDetails changeMemberRole(UUID roomId, Profile me, UUID memberProfileId, RoomRole newRole) {
		roomAccessChecker.requireRole(roomId, me.getId(), RoomRole.OWNER);
		requireEditorOrViewer(newRole);

		RoomMember membership = findMembership(roomId, memberProfileId);
		if (membership.getRole() == RoomRole.OWNER) {
			throw ApiException.badRequest("The owner's role can't be changed");
		}
		membership.changeRole(newRole);

		// Handled by RoomMembershipPublisher once this transaction commits.
		eventPublisher.publishEvent(new RoomMembershipChangedEvent(roomId, memberProfileId));

		Profile profile = findProfile(memberProfileId);
		return new MemberDetails(profile.getId(), profile.getHandle(), profile.getDisplayName(), newRole);
	}

	/**
	 * Removes a member from the room. The owner can remove anyone else,
	 * and any other member can remove themselves to leave the room.
	 */
	@Transactional
	public void removeMember(UUID roomId, Profile me, UUID memberProfileId) {
		boolean isLeaving = me.getId().equals(memberProfileId);
		if (isLeaving) {
			// Any role may leave, so only check that they are a member at all.
			roomAccessChecker.requireRole(roomId, me.getId(), RoomRole.VIEWER);
		} else {
			roomAccessChecker.requireRole(roomId, me.getId(), RoomRole.OWNER);
		}

		RoomMember membership = findMembership(roomId, memberProfileId);
		if (membership.getRole() == RoomRole.OWNER) {
			throw ApiException.badRequest("The owner can't leave or be removed from the room");
		}

		roomMemberRepository.delete(membership);

		if (!isLeaving) {
			// The removed person may still have an invite link, and could use it to come straight back.
			roomInviteRepository.deleteAllForRoom(roomId);
		}

		// Makes the realtime service close their open sockets. Handled by RoomMembershipPublisher once this transaction commits.
		eventPublisher.publishEvent(new RoomMembershipChangedEvent(roomId, memberProfileId));
	}

	/**
	 * Throws 409 if the room is already full. Call this inside the transaction that adds the member:
	 * it locks the room row, so another request adding a member to the same room waits until this
	 * transaction ends, and then counts the member we added.
	 */
	void requireSpaceForOneMoreMember(UUID roomId) {
		Optional<Room> lockedRoom = roomRepository.findWithLockById(roomId);
		if (lockedRoom.isEmpty()) {
			throw ApiException.notFound("Room not found");
		}

		long memberCount = roomMemberRepository.countByRoomId(roomId);
		if (memberCount >= MAX_MEMBERS_PER_ROOM) {
			throw ApiException.conflict("This room is full. A room can have at most " + MAX_MEMBERS_PER_ROOM + " members");
		}
	}

	private RoomDetails buildRoomDetails(Room room, RoomRole myRole) {
		List<RoomMember> memberships = roomMemberRepository.findByRoomId(room.getId());
		sortOwnerFirstThenByJoinTime(memberships);

		// Load every member's profile with one query, then look each one up by ID.
		List<UUID> profileIds = new ArrayList<>();
		for (RoomMember membership : memberships) {
			profileIds.add(membership.getProfileId());
		}
		Map<UUID, Profile> profilesById = new HashMap<>();
		for (Profile profile : profileRepository.findAllById(profileIds)) {
			profilesById.put(profile.getId(), profile);
		}

		List<MemberDetails> members = new ArrayList<>();
		for (RoomMember membership : memberships) {
			Profile profile = profilesById.get(membership.getProfileId());
			members.add(new MemberDetails(profile.getId(), profile.getHandle(), profile.getDisplayName(), membership.getRole()));
		}

		return new RoomDetails(room.getId(), room.getName(), myRole, members);
	}

	private static void sortOwnerFirstThenByJoinTime(List<RoomMember> memberships) {
		memberships.sort((first, second) -> {
			boolean firstIsOwner = first.getRole() == RoomRole.OWNER;
			boolean secondIsOwner = second.getRole() == RoomRole.OWNER;
			if (firstIsOwner && !secondIsOwner) {
				return -1;
			}
			if (secondIsOwner && !firstIsOwner) {
				return 1;
			}
			return first.getJoinedAt().compareTo(second.getJoinedAt());
		});
	}

	private Room findRoom(UUID roomId) {
		Optional<Room> room = roomRepository.findById(roomId);
		if (room.isEmpty()) {
			throw ApiException.notFound("Room not found");
		}
		return room.get();
	}

	private RoomMember findMembership(UUID roomId, UUID profileId) {
		Optional<RoomMember> membership = roomMemberRepository.findByRoomIdAndProfileId(roomId, profileId);
		if (membership.isEmpty()) {
			throw ApiException.notFound("That person is not in this room");
		}
		return membership.get();
	}

	private Profile findProfile(UUID profileId) {
		Optional<Profile> profile = profileRepository.findById(profileId);
		if (profile.isEmpty()) {
			throw ApiException.notFound("User not found");
		}
		return profile.get();
	}

	/** There is exactly one owner, set when the room is created, so other members can only be editors or viewers. */
	static void requireEditorOrViewer(RoomRole role) {
		if (role == null) {
			throw ApiException.badRequest("Choose a role: EDITOR or VIEWER");
		}
		if (role == RoomRole.OWNER) {
			throw ApiException.badRequest("A room has only one owner. Choose EDITOR or VIEWER");
		}
	}

	/** Trims the name and checks it fits the rules of the name column. */
	static String cleanRoomName(String requestedName) {
		if (requestedName == null) {
			throw ApiException.badRequest("Enter a room name");
		}

		String name = requestedName.strip();
		if (name.isEmpty()) {
			throw ApiException.badRequest("Enter a room name");
		}

		// Count characters the way Postgres does (code points), so emoji count as one character.
		int characterCount = name.codePointCount(0, name.length());
		if (characterCount > MAX_ROOM_NAME_LENGTH) {
			throw ApiException.badRequest("Room names can be at most " + MAX_ROOM_NAME_LENGTH + " characters");
		}

		return name;
	}

}
