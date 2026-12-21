package com.studycollab.identity;

import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/**
 * Finds and creates profiles.
 *
 * A profile is created the first time someone signs in. Its handle is generated from the display name,
 * with a number added when that handle is already taken ("alice", "alice2", "alice3", ...).
 */
@Service
public class ProfileService {

	/** The display name used when the ID token has no usable "name" claim. */
	static final String FALLBACK_DISPLAY_NAME = "Student";

	/** Must match profiles_display_name_length in V1__create_profiles.sql. */
	static final int MAX_DISPLAY_NAME_LENGTH = 50;

	/** Up to this number, try "alice2", "alice3", ... in order. */
	private static final int LAST_NUMBERED_ATTEMPT = 9;

	/** After that, try random numbers ("alice4817"), so a popular name doesn't need hundreds of lookups. */
	private static final int MAX_ATTEMPTS = 20;

	private final ProfileRepository profileRepository;
	private final HandleGenerator handleGenerator;

	public ProfileService(ProfileRepository profileRepository, HandleGenerator handleGenerator) {
		this.profileRepository = profileRepository;
		this.handleGenerator = handleGenerator;
	}

	public Optional<Profile> findProfile(String cognitoSub) {
		return profileRepository.findByCognitoSub(cognitoSub);
	}

	/**
	 * Returns the user's profile, creating it first if this is their first sign-in.
	 *
	 * Safe to call more than once, even at the same time from two browser tabs:
	 * the database allows only one profile per Cognito user, and the loser of that race
	 * gets the winner's profile back.
	 *
	 * This method is deliberately not @Transactional. Each save runs in its own transaction,
	 * so a failed insert can be followed by another query.
	 */
	public Profile createProfileIfMissing(String cognitoSub, String nameFromToken) {
		Optional<Profile> existingProfile = profileRepository.findByCognitoSub(cognitoSub);
		if (existingProfile.isPresent()) {
			return existingProfile.get();
		}

		String displayName = cleanDisplayName(nameFromToken);
		String baseHandle = handleGenerator.baseHandleFrom(displayName);

		for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
			String handle = chooseHandleForAttempt(baseHandle, attempt);
			if (profileRepository.existsByHandle(handle)) {
				continue;
			}

			try {
				return profileRepository.saveAndFlush(new Profile(cognitoSub, handle, displayName));
			} catch (DataIntegrityViolationException exception) {
				// Something else was saved between our check and our insert. Either:
				// 1. this same user's other request created their profile first, so return that one, or
				// 2. another user just took this handle, so try the next one.
				Optional<Profile> profileCreatedMeanwhile = profileRepository.findByCognitoSub(cognitoSub);
				if (profileCreatedMeanwhile.isPresent()) {
					return profileCreatedMeanwhile.get();
				}
			}
		}

		throw new IllegalStateException("Could not find a free handle for " + baseHandle + " after " + MAX_ATTEMPTS + " attempts");
	}

	private String chooseHandleForAttempt(String baseHandle, int attempt) {
		if (attempt == 1) {
			return baseHandle;
		}
		if (attempt <= LAST_NUMBERED_ATTEMPT) {
			return handleGenerator.handleWithNumber(baseHandle, attempt);
		}
		int randomNumber = ThreadLocalRandom.current().nextInt(1000, 100000);
		return handleGenerator.handleWithNumber(baseHandle, randomNumber);
	}

	/** Makes the name from the ID token fit the rules of the display_name column. */
	static String cleanDisplayName(String nameFromToken) {
		if (nameFromToken == null) {
			return FALLBACK_DISPLAY_NAME;
		}

		String displayName = nameFromToken.strip();
		if (displayName.isEmpty()) {
			return FALLBACK_DISPLAY_NAME;
		}

		// Count characters the way Postgres does (code points), so emoji and other
		// two-part characters are never cut in half.
		int characterCount = displayName.codePointCount(0, displayName.length());
		if (characterCount > MAX_DISPLAY_NAME_LENGTH) {
			int endIndex = displayName.offsetByCodePoints(0, MAX_DISPLAY_NAME_LENGTH);
			displayName = displayName.substring(0, endIndex).strip();
		}

		return displayName;
	}

}
