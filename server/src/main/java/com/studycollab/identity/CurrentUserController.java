package com.studycollab.identity;

import java.util.Optional;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.studycollab.common.security.CognitoIdTokenReader;

/**
 * Tells the signed-in user who they are, and creates their profile on their first sign-in.
 *
 * The web app calls GET /api/me after sign-in. A 404 means this user has no profile yet,
 * so the web app calls POST /api/me/profile once with its ID token, and the profile is created
 * with a handle generated from the display name in that token.
 */
@RestController
// Written out in full because our Profile entity has the same name as Spring's @Profile annotation.
@org.springframework.context.annotation.Profile("api")
public class CurrentUserController {

	private final ProfileService profileService;
	private final CognitoIdTokenReader idTokenReader;

	public CurrentUserController(ProfileService profileService, CognitoIdTokenReader idTokenReader) {
		this.profileService = profileService;
		this.idTokenReader = idTokenReader;
	}

	@GetMapping("/api/me")
	public ResponseEntity<ProfileResponse> getCurrentUser(@AuthenticationPrincipal Jwt accessToken) {
		// "sub" is the user's permanent Cognito ID. It never changes, even if they change their email.
		String cognitoSub = accessToken.getSubject();

		Optional<Profile> profile = profileService.findProfile(cognitoSub);
		if (profile.isEmpty()) {
			return ResponseEntity.notFound().build();
		}

		return ResponseEntity.ok(ProfileResponse.from(profile.get()));
	}

	@PostMapping("/api/me/profile")
	public ResponseEntity<ProfileResponse> createProfile(
			@AuthenticationPrincipal Jwt accessToken,
			@RequestBody CreateProfileRequest request) {
		if (request.idToken() == null || request.idToken().isBlank()) {
			return ResponseEntity.badRequest().build();
		}

		Jwt idToken;
		try {
			idToken = idTokenReader.read(request.idToken());
		} catch (JwtException exception) {
			return ResponseEntity.badRequest().build();
		}

		// Both tokens must belong to the same person. Otherwise someone could create
		// their profile using a name taken from another user's ID token.
		String cognitoSub = accessToken.getSubject();
		if (!cognitoSub.equals(idToken.getSubject())) {
			return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
		}

		String nameFromToken = idToken.getClaimAsString("name");
		Profile profile = profileService.createProfileIfMissing(cognitoSub, nameFromToken);
		return ResponseEntity.ok(ProfileResponse.from(profile));
	}

	public record CreateProfileRequest(String idToken) {
	}

	public record ProfileResponse(UUID userId, String handle, String displayName) {

		static ProfileResponse from(Profile profile) {
			return new ProfileResponse(profile.getId(), profile.getHandle(), profile.getDisplayName());
		}

	}

}
