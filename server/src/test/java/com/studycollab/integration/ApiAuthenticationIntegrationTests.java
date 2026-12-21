package com.studycollab.integration;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.studycollab.TestcontainersConfiguration;

/**
 * Checks that the API profile only lets requests through when they carry a valid JWT.
 *
 * The jwt() helper skips the signature check and hands Spring an already-decoded token,
 * so these tests do not need a real Cognito user pool.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("api")
class ApiAuthenticationIntegrationTests {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void healthCheckWorksWithoutAToken() throws Exception {
		mockMvc.perform(get("/actuator/health"))
				.andExpect(status().isOk());
	}

	@Test
	void requestWithoutATokenIsRejected() throws Exception {
		mockMvc.perform(get("/api/me"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void requestWithAMalformedTokenIsRejected() throws Exception {
		mockMvc.perform(get("/api/me").header("Authorization", "Bearer not-a-real-jwt"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void requestWithAValidTokenIsAccepted() throws Exception {
		// 404 rather than 401: the token was accepted, but this user has no profile yet.
		// CurrentUserIntegrationTests covers creating and returning the profile.
		mockMvc.perform(get("/api/me").with(jwt().jwt(token -> token.subject("user-123"))))
				.andExpect(status().isNotFound());
	}

	@Test
	void browserOnTheWebAppOriginIsAllowedToCallTheApi() throws Exception {
		mockMvc.perform(get("/api/me")
						.header("Origin", "http://localhost:3000")
						.with(jwt()))
				.andExpect(status().isNotFound())
				.andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"));
	}

}
