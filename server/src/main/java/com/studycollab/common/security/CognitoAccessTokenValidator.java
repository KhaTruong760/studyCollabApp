package com.studycollab.common.security;

import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Checks the two Cognito-specific claims that the standard Spring validators do not know about.
 *
 * Cognito issues two kinds of JWT: ID tokens and access tokens. Our API only accepts access tokens,
 * and only ones issued to our own app client. Cognito access tokens have no "aud" claim; the app client
 * ID is in "client_id" instead, so that is what we compare.
 */
public class CognitoAccessTokenValidator implements OAuth2TokenValidator<Jwt> {

	private static final String TOKEN_USE_CLAIM = "token_use";
	private static final String CLIENT_ID_CLAIM = "client_id";
	private static final String EXPECTED_TOKEN_USE = "access";

	private final String expectedClientId;

	public CognitoAccessTokenValidator(String expectedClientId) {
		this.expectedClientId = expectedClientId;
	}

	@Override
	public OAuth2TokenValidatorResult validate(Jwt token) {
		String tokenUse = token.getClaimAsString(TOKEN_USE_CLAIM);
		if (!EXPECTED_TOKEN_USE.equals(tokenUse)) {
			return failure("Expected a Cognito access token, but token_use was " + tokenUse);
		}

		String clientId = token.getClaimAsString(CLIENT_ID_CLAIM);
		if (!expectedClientId.equals(clientId)) {
			return failure("The token was issued to a different app client");
		}

		return OAuth2TokenValidatorResult.success();
	}

	private static OAuth2TokenValidatorResult failure(String description) {
		OAuth2Error error = new OAuth2Error(OAuth2ErrorCodes.INVALID_TOKEN, description, null);
		return OAuth2TokenValidatorResult.failure(error);
	}

}
