package com.studycollab.rooms;

/**
 * What a member is allowed to do in a room. Each role can do everything the roles below it can.
 *
 * Stored by name in room_members.role, so the names must match room_members_role_check in V2__create_rooms_and_members.sql.
 */
public enum RoomRole {

	/** Can only look at the room's documents, annotations and tasks. */
	VIEWER(1),

	/** Can also upload, annotate and edit tasks. */
	EDITOR(2),

	/** Can also rename the room and manage members. Each room has exactly one owner. */
	OWNER(3);

	private final int rank;

	RoomRole(int rank) {
		this.rank = rank;
	}

	/** For example, EDITOR.isAtLeast(VIEWER) is true, and VIEWER.isAtLeast(EDITOR) is false. */
	public boolean isAtLeast(RoomRole minimumRole) {
		return this.rank >= minimumRole.rank;
	}

}
