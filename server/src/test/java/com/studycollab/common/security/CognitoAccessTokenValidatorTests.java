package com.studycollab.common.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

class CognitoAccessTokenValidatorTests {

	private static final String OUR_CLIENT_ID = "our-client";

	private final CognitoAccessTokenValidator validator = new CognitoAccessTokenValidator(OUR_CLIENT_ID);

	@Test
	void acceptsAnAccessTokenForOurClient() {
		Jwt token = buildToken("access", OUR_CLIENT_ID);

		OAuth2TokenValidatorResult result = validator.validate(token);

		assertThat(result.hasErrors()).isFalse();
	}

	@Test
	void rejectsAnIdToken() {
		Jwt token = buildToken("id", OUR_CLIENT_ID);

		OAuth2TokenValidatorResult result = validator.validate(token);

		assertThat(result.hasErrors()).isTrue();
	}

	@Test
	void rejectsAnAccessTokenForAnotherClient() {
		Jwt token = buildToken("access", "some-other-client");

		OAuth2TokenValidatorResult result = validator.validate(token);

		assertThat(result.hasErrors()).isTrue();
	}

	private static Jwt buildToken(String tokenUse, String clientId) {
		return Jwt.withTokenValue("test-token")
				.header("alg", "RS256")
				.subject("user-123")
				.claim("token_use", tokenUse)
				.claim("client_id", clientId)
				.issuedAt(Instant.now())
				.expiresAt(Instant.now().plusSeconds(3600))
				.build();
	}

}
