package com.studycollab.common.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

class CognitoIdTokenValidatorTests {

	private static final String OUR_CLIENT_ID = "our-client";

	private final CognitoIdTokenValidator validator = new CognitoIdTokenValidator(OUR_CLIENT_ID);

	@Test
	void acceptsAnIdTokenForOurClient() {
		Jwt token = buildToken("id", OUR_CLIENT_ID);

		OAuth2TokenValidatorResult result = validator.validate(token);

		assertThat(result.hasErrors()).isFalse();
	}

	@Test
	void rejectsAnAccessToken() {
		Jwt token = buildToken("access", OUR_CLIENT_ID);

		OAuth2TokenValidatorResult result = validator.validate(token);

		assertThat(result.hasErrors()).isTrue();
	}

	@Test
	void rejectsAnIdTokenForAnotherClient() {
		Jwt token = buildToken("id", "some-other-client");

		OAuth2TokenValidatorResult result = validator.validate(token);

		assertThat(result.hasErrors()).isTrue();
	}

	private static Jwt buildToken(String tokenUse, String audience) {
		return Jwt.withTokenValue("test-token")
				.header("alg", "RS256")
				.subject("user-123")
				.claim("token_use", tokenUse)
				.audience(List.of(audience))
				.issuedAt(Instant.now())
				.expiresAt(Instant.now().plusSeconds(3600))
				.build();
	}

}
