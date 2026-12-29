package com.studycollab.realtime;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Security rules for the realtime profile.
 *
 * A WebSocket starts as a normal HTTP request (the handshake), so Spring Security can check the Cognito
 * access token there, the same way it does for the API. Without a valid token the socket never opens.
 * Whether the person may see the room is checked in {@link AnnotationSocketHandler}.
 */
@Configuration
@Profile("realtime")
public class RealtimeSecurityConfig {

	@Bean
	public SecurityFilterChain realtimeSecurityFilterChain(HttpSecurity http) throws Exception {
		http.authorizeHttpRequests(requests -> requests
				.requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
				.requestMatchers("/ws").authenticated()
				.anyRequest().denyAll());
		http.oauth2ResourceServer(resourceServer -> resourceServer
				.bearerTokenResolver(new WebSocketTokenResolver())
				.jwt(Customizer.withDefaults()));
		http.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
		return http.build();
	}

}
