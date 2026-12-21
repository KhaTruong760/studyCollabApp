package com.studycollab.identity;

import java.text.Normalizer;
import java.util.Locale;

import org.springframework.stereotype.Component;

/**
 * Turns a display name into a handle that fits the rules in V1__create_profiles.sql:
 * 3 to 30 characters, only lowercase letters, digits and underscores.
 *
 * Examples: "Alice Nguyen" becomes "alice_nguyen", and "Đỗ Minh" becomes "do_minh".
 * This class does not check whether the handle is free; ProfileService does that.
 */
@Component
public class HandleGenerator {

	public static final int MIN_LENGTH = 3;
	public static final int MAX_LENGTH = 30;

	/** Used when nothing usable is left of the display name, for example a name written in Chinese characters. */
	public static final String FALLBACK_HANDLE = "student";

	/** Builds the first handle to try for a display name. */
	public String baseHandleFrom(String displayName) {
		String lowercase = displayName.toLowerCase(Locale.ROOT);

		// "đ" is its own letter, not "d" plus an accent mark, so the accent removal below would not change it.
		lowercase = lowercase.replace('đ', 'd');

		// Split each accented letter into the plain letter plus the accent mark, then delete the marks.
		// For example "ễ" becomes "e".
		String decomposed = Normalizer.normalize(lowercase, Normalizer.Form.NFD);
		String withoutAccents = decomposed.replaceAll("\\p{M}", "");

		// Every run of other characters (spaces, punctuation, letters we can't convert) becomes one underscore.
		String underscored = withoutAccents.replaceAll("[^a-z0-9]+", "_");
		String handle = removeUnderscoresAtTheEnds(underscored);

		if (handle.length() > MAX_LENGTH) {
			handle = handle.substring(0, MAX_LENGTH);
			handle = removeUnderscoresAtTheEnds(handle);
		}

		if (handle.length() < MIN_LENGTH) {
			return FALLBACK_HANDLE;
		}
		return handle;
	}

	/**
	 * Adds a number to the end of a handle, for when the handle is already taken.
	 * The handle is shortened first if needed, so the result still fits in MAX_LENGTH.
	 * For example ("alice", 2) gives "alice2".
	 */
	public String handleWithNumber(String baseHandle, int number) {
		String numberText = String.valueOf(number);
		int roomForBase = MAX_LENGTH - numberText.length();

		String shortenedBase = baseHandle;
		if (shortenedBase.length() > roomForBase) {
			shortenedBase = shortenedBase.substring(0, roomForBase);
		}

		return shortenedBase + numberText;
	}

	private static String removeUnderscoresAtTheEnds(String text) {
		String result = text;
		while (result.startsWith("_")) {
			result = result.substring(1);
		}
		while (result.endsWith("_")) {
			result = result.substring(0, result.length() - 1);
		}
		return result;
	}

}
