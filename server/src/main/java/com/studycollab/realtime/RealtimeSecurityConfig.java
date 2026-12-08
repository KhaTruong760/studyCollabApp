package com.studycollab.realtime;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Security rules for the realtime profile.
 *
 * TEMPORARY :the WebSocket endpoint is open to anyone so two browsers can test drawing together.
 * Later on replace this with Cognito JWT checks on the WebSocket handshake.
 */
@Configuration
@Profile("realtime")
public class RealtimeSecurityConfig {

	@Bean
	public SecurityFilterChain realtimeSecurityFilterChain(HttpSecurity http) throws Exception {
		http.authorizeHttpRequests(requests -> requests
				.requestMatchers("/ws", "/actuator/health", "/actuator/health/**").permitAll()
				.anyRequest().denyAll());
		return http.build();
	}

}
