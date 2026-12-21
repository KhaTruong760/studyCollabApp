package com.studycollab.identity;

import java.util.Optional;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import com.studycollab.common.web.ApiException;

/**
 * Finds the profile of the user who sent the request.
 *
 * Every room endpoint needs this, because memberships point at profiles, not at Cognito users.
 * The web app creates the profile right after sign-in (see CurrentUserController),
 * so a missing profile means the client skipped that step.
 */
@Component
public class CurrentProfileLookup {

	private final ProfileRepository profileRepository;

	public CurrentProfileLookup(ProfileRepository profileRepository) {
		this.profileRepository = profileRepository;
	}

	public Profile requireProfile(Jwt accessToken) {
		String cognitoSub = accessToken.getSubject();

		Optional<Profile> profile = profileRepository.findByCognitoSub(cognitoSub);
		if (profile.isEmpty()) {
			throw ApiException.forbidden("Create your profile first with POST /api/me/profile");
		}
		return profile.get();
	}

}
