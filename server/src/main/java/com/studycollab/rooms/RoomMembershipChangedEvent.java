package com.studycollab.rooms;

import java.util.UUID;

/**
 * Says that someone was removed from a room, left it, or got a different role.
 *
 * It only says that something changed, not what. Whoever receives it reads the current membership
 * from the database, so events that arrive twice or out of order do no harm.
 */
public record RoomMembershipChangedEvent(UUID roomId, UUID profileId) {
}
