package com.studycollab.rooms;

import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.studycollab.common.web.ApiException;

/**
 * The single place that decides whether someone may do something in a room.
 *
 * Every room operation should go through requireRole, whether it comes from REST,
 * a presigned S3 link or the WebSocket, so the rules are the same everywhere.
 */
@Component
public class RoomAccessChecker {

	private final RoomMemberRepository roomMemberRepository;

	public RoomAccessChecker(RoomMemberRepository roomMemberRepository) {
		this.roomMemberRepository = roomMemberRepository;
	}

	/** The person's role in the room, or empty if they are not a member. */
	public Optional<RoomRole> findRole(UUID roomId, UUID profileId) {
		Optional<RoomMember> membership = roomMemberRepository.findByRoomIdAndProfileId(roomId, profileId);
		if (membership.isEmpty()) {
			return Optional.empty();
		}
		return Optional.of(membership.get().getRole());
	}

	/**
	 * Returns the person's membership if they have at least the given role in the room.
	 *
	 * Non-members get 404, the same as for a room that doesn't exist, so nobody can find out
	 * which room IDs exist. Members whose role is too low get 403.
	 */
	public RoomMember requireRole(UUID roomId, UUID profileId, RoomRole minimumRole) {
		Optional<RoomMember> membership = roomMemberRepository.findByRoomIdAndProfileId(roomId, profileId);
		if (membership.isEmpty()) {
			throw ApiException.notFound("Room not found");
		}

		RoomRole role = membership.get().getRole();
		if (!role.isAtLeast(minimumRole)) {
			throw ApiException.forbidden("This needs the " + minimumRole + " role, but you are " + role);
		}

		return membership.get();
	}

}
