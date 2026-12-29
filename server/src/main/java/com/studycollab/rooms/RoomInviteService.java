package com.studycollab.rooms;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.studycollab.common.web.ApiException;
import com.studycollab.identity.Profile;
import com.studycollab.rooms.RoomResponses.CreatedInvite;
import com.studycollab.rooms.RoomResponses.InvitePreview;
import com.studycollab.rooms.RoomResponses.MemberDetails;
import com.studycollab.rooms.RoomResponses.RoomDetails;

/**
 * Creating invite links and joining rooms with them.
 *
 * Rules:
 * - Only the owner can create a link, and chooses whether it makes people editors or viewers.
 * - Any signed-in user who has the link can preview the room and join it, until the link expires.
 * - Joining a room you are already in changes nothing, so a link never changes an existing member's role.
 * - Joining counts towards the room's member limit, the same as being added by the owner.
 * - When the owner removes someone, all links to the room stop working (see RoomService.removeMember).
 */
@Service
public class RoomInviteService {

	private final RoomInviteRepository roomInviteRepository;
	private final RoomMemberRepository roomMemberRepository;
	private final RoomAccessChecker roomAccessChecker;
	private final RoomService roomService;

	public RoomInviteService(
			RoomInviteRepository roomInviteRepository,
			RoomMemberRepository roomMemberRepository,
			RoomAccessChecker roomAccessChecker,
			RoomService roomService) {
		this.roomInviteRepository = roomInviteRepository;
		this.roomMemberRepository = roomMemberRepository;
		this.roomAccessChecker = roomAccessChecker;
		this.roomService = roomService;
	}

	/** Creates a link. The token is only returned here; it can't be looked up again later. */
	@Transactional
	public CreatedInvite createInvite(UUID roomId, Profile me, RoomRole role) {
		roomAccessChecker.requireRole(roomId, me.getId(), RoomRole.OWNER);
		RoomService.requireEditorOrViewer(role);

		String token = InviteTokens.generate();
		String tokenHash = InviteTokens.hash(token);
		RoomInvite invite = new RoomInvite(roomId, me.getId(), tokenHash, role, Instant.now());
		roomInviteRepository.save(invite);

		return new CreatedInvite(token, role, invite.getExpiresAt());
	}

	/** What the invite page shows before someone decides to join. */
	@Transactional(readOnly = true)
	public InvitePreview previewInvite(String token) {
		Optional<RoomInvite> foundInvite = roomInviteRepository.findByTokenHash(InviteTokens.hash(token));
		RoomInvite invite = requireUsable(foundInvite);

		// Read the room as the inviter, because the person looking at the preview is not a member yet.
		RoomDetails room = roomService.getRoom(invite.getRoomId(), invite.getInvitedBy());

		String inviterName = null;
		List<String> memberNames = new ArrayList<>();
		for (MemberDetails member : room.members()) {
			memberNames.add(member.displayName());
			if (member.userId().equals(invite.getInvitedBy())) {
				inviterName = member.displayName();
			}
		}

		return new InvitePreview(room.name(), inviterName, invite.getRole(), memberNames, invite.getExpiresAt());
	}

	/** Adds the person to the room with the link's role, and returns the room so the web app can open it. */
	@Transactional
	public RoomDetails acceptInvite(String token, Profile me) {
		Optional<RoomInvite> foundInvite = roomInviteRepository.findWithLockByTokenHash(InviteTokens.hash(token));
		RoomInvite invite = requireUsable(foundInvite);
		UUID roomId = invite.getRoomId();

		boolean isAlreadyMember = roomMemberRepository.existsByRoomIdAndProfileId(roomId, me.getId());
		if (!isAlreadyMember) {
			roomService.requireSpaceForOneMoreMember(roomId);
			RoomMember membership = new RoomMember(roomId, me.getId(), invite.getRole());
			roomMemberRepository.save(membership);
		}

		return roomService.getRoom(roomId, me.getId());
	}

	private static RoomInvite requireUsable(Optional<RoomInvite> foundInvite) {
		if (foundInvite.isEmpty()) {
			throw ApiException.notFound("This invite link is not valid");
		}

		RoomInvite invite = foundInvite.get();
		if (invite.isExpired()) {
			throw ApiException.gone("This invite link has expired. Ask for a new one");
		}
		return invite;
	}

}
