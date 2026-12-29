package com.studycollab.common.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

/**
 * Checks Cognito access tokens. Shared by the API and realtime profiles,
 * so REST requests and WebSocket connections accept exactly the same tokens.
 */
@Configuration
@Profile({ "api", "realtime" })
public class CognitoJwtDecoderConfig {

	private final String issuerUri;
	private final String clientId;

	public CognitoJwtDecoderConfig(
			@Value("${app.auth.issuer-uri}") String issuerUri,
			@Value("${app.auth.client-id}") String clientId) {
		this.issuerUri = issuerUri;
		this.clientId = clientId;
	}

	/**
	 * Builds the decoder that turns the bearer token into a {@link Jwt}.
	 *
	 * We point it straight at the key set URL instead of using Spring's issuer-uri discovery,
	 * so the app can start without reaching Cognito. The keys are downloaded on the first request.
	 */
	@Bean
	public JwtDecoder jwtDecoder() {
		String jwkSetUri = issuerUri + "/.well-known/jwks.json";
		NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build();

		// Checks the expiry time and that the token came from our user pool.
		OAuth2TokenValidator<Jwt> issuerAndExpiryValidator = JwtValidators.createDefaultWithIssuer(issuerUri);
		// Checks that it is an access token for our app client.
		OAuth2TokenValidator<Jwt> cognitoValidator = new CognitoAccessTokenValidator(clientId);

		decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(issuerAndExpiryValidator, cognitoValidator));
		return decoder;
	}

}
