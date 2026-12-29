package com.studycollab.rooms;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Creates and hashes the secret tokens in invite links.
 *
 * Having the token is enough to join a room, so we treat it like a password: the database
 * only stores its hash, and the token itself is shown once, when the link is created.
 *
 * Passwords need a slow hash because people choose guessable ones. Our tokens are long and random,
 * so they can't be guessed and a fast hash like SHA-256 is enough.
 */
public final class InviteTokens {

	/** 32 bytes is 256 random bits, far too many to guess. */
	private static final int TOKEN_LENGTH_BYTES = 32;

	private static final SecureRandom SECURE_RANDOM = new SecureRandom();

	private InviteTokens() {
	}

	/** Returns a new random token that is safe to put in a URL. */
	public static String generate() {
		byte[] randomBytes = new byte[TOKEN_LENGTH_BYTES];
		SECURE_RANDOM.nextBytes(randomBytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
	}

	/** The same token always gives the same hash, so we can find an invite by hashing the token from the link. */
	public static String hash(String token) {
		try {
			MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
			byte[] hashBytes = sha256.digest(token.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(hashBytes);
		} catch (NoSuchAlgorithmException exception) {
			// Every Java installation must include SHA-256, so this never happens.
			throw new IllegalStateException("SHA-256 is not available", exception);
		}
	}

}
