package com.studycollab.common.security;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Security rules for the API profile.
 *
 * Every request except the health check must carry a Cognito access token in the
 * "Authorization: Bearer ..." header. Spring's OAuth2 Resource Server checks the token's signature
 * against Cognito's published keys, then the validators below check its issuer, expiry and claims.
 *
 * There are no server-side sessions and no cookies, so CSRF protection is not needed.
 */
@Configuration
@Profile("api")
public class ApiSecurityConfig {

	private final String issuerUri;
	private final String clientId;
	private final String[] allowedOrigins;

	public ApiSecurityConfig(
			@Value("${app.auth.issuer-uri}") String issuerUri,
			@Value("${app.auth.client-id}") String clientId,
			@Value("${app.api.allowed-origins}") String[] allowedOrigins) {
		this.issuerUri = issuerUri;
		this.clientId = clientId;
		this.allowedOrigins = allowedOrigins;
	}

	@Bean
	public SecurityFilterChain apiSecurityFilterChain(HttpSecurity http) throws Exception {
		http.authorizeHttpRequests(requests -> requests
				.requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
				.anyRequest().authenticated());
		http.oauth2ResourceServer(resourceServer -> resourceServer.jwt(Customizer.withDefaults()));
		http.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
		http.csrf(csrf -> csrf.disable());
		http.cors(Customizer.withDefaults());
		return http.build();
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

	/** Lets the Next.js app, which runs on a different origin, call the API from the browser. */
	@Bean
	public CorsConfigurationSource corsConfigurationSource() {
		CorsConfiguration configuration = new CorsConfiguration();
		configuration.setAllowedOrigins(List.of(allowedOrigins));
		configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
		configuration.setAllowedHeaders(List.of("Authorization", "Content-Type"));

		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/**", configuration);
		return source;
	}

}
