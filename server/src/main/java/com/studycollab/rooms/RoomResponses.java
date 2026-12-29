package com.studycollab.rooms;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * The JSON shapes the room endpoints return. Grouped in one file because they are small and used together.
 */
public final class RoomResponses {

	private RoomResponses() {
	}

	/** One room in the "my rooms" list. */
	public record RoomSummary(UUID id, String name, RoomRole myRole) {
	}

	/** A room with everyone in it, for the room page and the settings dialog. */
	public record RoomDetails(UUID id, String name, RoomRole myRole, List<MemberDetails> members) {
	}

	/** One member, with the profile details needed to show them. userId is the profile ID. */
	public record MemberDetails(UUID userId, String handle, String displayName, RoomRole role) {
	}

	/** A new invite link. This is the only response that ever contains the token. */
	public record CreatedInvite(String token, RoomRole role, Instant expiresAt) {
	}

	/** What someone with an invite link sees before joining. Has names only, because they are not a member yet. */
	public record InvitePreview(
			String roomName,
			String invitedByName,
			RoomRole role,
			List<String> memberNames,
			Instant expiresAt) {
	}

}
