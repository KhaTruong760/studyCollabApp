package com.studycollab.realtime;

/**
 * One person connected to a document.
 *
 * Someone with the document open in two tabs is two participants, so each tab gets its own ID and cursor.
 *
 * @param userId a random ID for this connection
 * @param name   the display name from their profile, shown next to the cursor
 * @param color  the cursor colour, as a hex string such as "#e11d48"
 */
public record Participant(String userId, String name, String color) {
}
