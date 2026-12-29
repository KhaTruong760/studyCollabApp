package com.studycollab.common.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;

/**
 * Reads a Cognito ID token that the web app sends in a request body, after checking that it is genuine.
 *
 * Requests are authenticated with the access token, but the access token does not contain the user's
 * details. The ID token does (for example the display name in "name"), so the web app sends it once
 * when the user's profile is created.
 *
 * This is not a JwtDecoder bean on purpose: Spring Security would not know which of two decoders
 * to use for the Authorization header.
 */
@Component
@Profile("api")
public class CognitoIdTokenReader {

	private final NimbusJwtDecoder decoder;

	public CognitoIdTokenReader(
			@Value("${app.auth.issuer-uri}") String issuerUri,
			@Value("${app.auth.client-id}") String clientId) {
		// Same key set as the access tokens in CognitoJwtDecoderConfig: both are signed by our user pool.
		String jwkSetUri = issuerUri + "/.well-known/jwks.json";
		this.decoder = NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build();

		// Checks the expiry time and that the token came from our user pool.
		OAuth2TokenValidator<Jwt> issuerAndExpiryValidator = JwtValidators.createDefaultWithIssuer(issuerUri);
		// Checks that it is an ID token for our app client.
		OAuth2TokenValidator<Jwt> cognitoValidator = new CognitoIdTokenValidator(clientId);

		this.decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(issuerAndExpiryValidator, cognitoValidator));
	}

	/**
	 * Checks the token's signature, issuer, expiry and type, and returns its claims.
	 *
	 * @throws JwtException if the token is not a valid ID token from our user pool
	 */
	public Jwt read(String idToken) {
		return decoder.decode(idToken);
	}

}
