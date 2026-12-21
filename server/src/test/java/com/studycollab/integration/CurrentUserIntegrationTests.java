package com.studycollab.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.studycollab.TestcontainersConfiguration;
import com.studycollab.common.security.CognitoIdTokenReader;
import com.studycollab.identity.ProfileRepository;

/**
 * Checks GET /api/me and creating a profile on first sign-in with POST /api/me/profile.
 *
 * The ID token reader is replaced with a mock, because checking a real ID token's signature
 * would need a real Cognito user pool. Each test tells the mock which claims a token string stands for.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("api")
class CurrentUserIntegrationTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ProfileRepository profileRepository;

	@MockitoBean
	private CognitoIdTokenReader idTokenReader;

	@BeforeEach
	void deleteAllProfiles() {
		profileRepository.deleteAll();
	}

	@Test
	void userWithoutAProfileGetsNotFound() throws Exception {
		mockMvc.perform(get("/api/me").with(jwt().jwt(token -> token.subject("sub-alice"))))
				.andExpect(status().isNotFound());
	}

	@Test
	void firstSignInCreatesAProfileWithAHandleFromTheDisplayName() throws Exception {
		givenIdToken("id-token-alice", "sub-alice", "Alice Nguyễn");

		createProfile("sub-alice", "id-token-alice")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.handle").value("alice_nguyen"))
				.andExpect(jsonPath("$.displayName").value("Alice Nguyễn"))
				.andExpect(jsonPath("$.userId").isNotEmpty());

		mockMvc.perform(get("/api/me").with(jwt().jwt(token -> token.subject("sub-alice"))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.handle").value("alice_nguyen"));
	}

	@Test
	void creatingTheProfileTwiceReturnsTheSameProfile() throws Exception {
		givenIdToken("id-token-alice", "sub-alice", "Alice");

		createProfile("sub-alice", "id-token-alice")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.handle").value("alice"));
		createProfile("sub-alice", "id-token-alice")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.handle").value("alice"));

		assertThat(profileRepository.count()).isEqualTo(1);
	}

	@Test
	void secondUserWithTheSameNameGetsANumberedHandle() throws Exception {
		givenIdToken("id-token-first", "sub-first", "Alice");
		givenIdToken("id-token-second", "sub-second", "Alice");

		createProfile("sub-first", "id-token-first")
				.andExpect(jsonPath("$.handle").value("alice"));
		createProfile("sub-second", "id-token-second")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.handle").value("alice2"));
	}

	@Test
	void idTokenOfAnotherUserIsRejected() throws Exception {
		givenIdToken("id-token-bob", "sub-bob", "Bob");

		createProfile("sub-alice", "id-token-bob")
				.andExpect(status().isForbidden());
	}

	@Test
	void invalidIdTokenIsRejected() throws Exception {
		when(idTokenReader.read("forged-token")).thenThrow(new BadJwtException("bad signature"));

		createProfile("sub-alice", "forged-token")
				.andExpect(status().isBadRequest());
	}

	@Test
	void missingIdTokenIsRejected() throws Exception {
		mockMvc.perform(post("/api/me/profile")
						.with(jwt().jwt(token -> token.subject("sub-alice")))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{}"))
				.andExpect(status().isBadRequest());
	}

	@Test
	void creatingAProfileWithoutAnAccessTokenIsRejected() throws Exception {
		mockMvc.perform(post("/api/me/profile")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"idToken\": \"id-token-alice\"}"))
				.andExpect(status().isUnauthorized());
	}

	/** Makes the mocked reader treat tokenValue as a valid ID token for the given user. */
	private void givenIdToken(String tokenValue, String cognitoSub, String name) {
		Jwt idToken = Jwt.withTokenValue(tokenValue)
				.header("alg", "RS256")
				.subject(cognitoSub)
				.claim("token_use", "id")
				.claim("name", name)
				.issuedAt(Instant.now())
				.expiresAt(Instant.now().plusSeconds(3600))
				.build();
		when(idTokenReader.read(tokenValue)).thenReturn(idToken);
	}

	/** Calls POST /api/me/profile as the user cognitoSub, sending idTokenValue in the body. */
	private ResultActions createProfile(String cognitoSub, String idTokenValue) throws Exception {
		String body = "{\"idToken\": \"" + idTokenValue + "\"}";
		return mockMvc.perform(post("/api/me/profile")
				.with(jwt().jwt(token -> token.subject(cognitoSub)))
				.contentType(MediaType.APPLICATION_JSON)
				.content(body));
	}

}
