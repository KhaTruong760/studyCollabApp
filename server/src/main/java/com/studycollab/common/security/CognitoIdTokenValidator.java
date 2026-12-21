package com.studycollab.common.security;

import java.util.List;

import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Checks that a JWT is a Cognito ID token issued to our app client.
 *
 * This is the opposite of {@link CognitoAccessTokenValidator}. ID tokens carry the user's details
 * (like "name") and keep the app client ID in the standard "aud" claim.
 */
public class CognitoIdTokenValidator implements OAuth2TokenValidator<Jwt> {

	private static final String TOKEN_USE_CLAIM = "token_use";
	private static final String EXPECTED_TOKEN_USE = "id";

	private final String expectedClientId;

	public CognitoIdTokenValidator(String expectedClientId) {
		this.expectedClientId = expectedClientId;
	}

	@Override
	public OAuth2TokenValidatorResult validate(Jwt token) {
		String tokenUse = token.getClaimAsString(TOKEN_USE_CLAIM);
		if (!EXPECTED_TOKEN_USE.equals(tokenUse)) {
			return failure("Expected a Cognito ID token, but token_use was " + tokenUse);
		}

		List<String> audience = token.getAudience();
		if (audience == null || !audience.contains(expectedClientId)) {
			return failure("The token was issued to a different app client");
		}

		return OAuth2TokenValidatorResult.success();
	}

	private static OAuth2TokenValidatorResult failure(String description) {
		OAuth2Error error = new OAuth2Error(OAuth2ErrorCodes.INVALID_TOKEN, description, null);
		return OAuth2TokenValidatorResult.failure(error);
	}

}
