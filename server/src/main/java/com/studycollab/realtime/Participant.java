package com.studycollab.realtime;

/**
 * One person connected to a document.
 *
 * Until accounts exist (week 3), the server makes up the user ID for each connection
 * and the browser picks its own display name.
 *
 * @param userId a random ID for this connection
 * @param name   the display name shown next to the cursor
 * @param color  the cursor colour, as a hex string such as "#e11d48"
 */
public record Participant(String userId, String name, String color) {
}
