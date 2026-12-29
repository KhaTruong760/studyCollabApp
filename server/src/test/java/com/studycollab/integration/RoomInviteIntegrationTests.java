package com.studycollab.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;
import com.studycollab.TestcontainersConfiguration;
import com.studycollab.identity.Profile;
import com.studycollab.identity.ProfileRepository;
import com.studycollab.rooms.InviteTokens;
import com.studycollab.rooms.Room;
import com.studycollab.rooms.RoomInvite;
import com.studycollab.rooms.RoomInviteRepository;
import com.studycollab.rooms.RoomMember;
import com.studycollab.rooms.RoomMemberRepository;
import com.studycollab.rooms.RoomRepository;
import com.studycollab.rooms.RoomRole;
import com.studycollab.rooms.RoomService;

/**
 * Checks the invite link endpoints and their rules against a real Postgres.
 *
 * Every test starts with Olivia owning a room, Eddie as an editor in it, and Nora outside it.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("api")
class RoomInviteIntegrationTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ProfileRepository profileRepository;

	@Autowired
	private RoomRepository roomRepository;

	@Autowired
	private RoomMemberRepository roomMemberRepository;

	@Autowired
	private RoomInviteRepository roomInviteRepository;

	private Profile olivia;
	private Profile eddie;
	private Profile nora;
	private Room room;

	@BeforeEach
	void createUsersAndARoom() {
		roomInviteRepository.deleteAll();
		roomMemberRepository.deleteAll();
		roomRepository.deleteAll();
		profileRepository.deleteAll();

		olivia = profileRepository.save(new Profile("sub-olivia", "olivia", "Olivia Owner"));
		eddie = profileRepository.save(new Profile("sub-eddie", "eddie", "Eddie Editor"));
		nora = profileRepository.save(new Profile("sub-nora", "nora", "Nora Nonmember"));

		room = roomRepository.save(new Room("Biology Midterm"));
		roomMemberRepository.save(new RoomMember(room.getId(), olivia.getId(), RoomRole.OWNER));
		roomMemberRepository.save(new RoomMember(room.getId(), eddie.getId(), RoomRole.EDITOR));
	}

	// ---- Creating a link ----

	@Test
	void ownerCanCreateALinkThatSomeoneElseCanJoinWith() throws Exception {
		String response = mockMvc.perform(post("/api/rooms/" + room.getId() + "/invites")
						.with(signedInAs(olivia))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"role\": \"VIEWER\"}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.role").value("VIEWER"))
				.andExpect(jsonPath("$.expiresAt").isString())
				.andReturn().getResponse().getContentAsString();
		String token = JsonPath.read(response, "$.token");

		mockMvc.perform(post("/api/invites/" + token + "/accept").with(signedInAs(nora)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(room.getId().toString()))
				.andExpect(jsonPath("$.myRole").value("VIEWER"))
				.andExpect(jsonPath("$.members.length()").value(3));

		mockMvc.perform(get("/api/rooms/" + room.getId()).with(signedInAs(nora)))
				.andExpect(status().isOk());
	}

	@Test
	void databaseStoresOnlyTheHashOfTheToken() throws Exception {
		String response = mockMvc.perform(post("/api/rooms/" + room.getId() + "/invites")
						.with(signedInAs(olivia))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"role\": \"EDITOR\"}"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		String token = JsonPath.read(response, "$.token");

		List<RoomInvite> invites = roomInviteRepository.findAll();
		assertThat(invites).hasSize(1);
		assertThat(invites.get(0).getTokenHash()).isNotEqualTo(token);
		assertThat(invites.get(0).getTokenHash()).isEqualTo(InviteTokens.hash(token));
	}

	@Test
	void editorCannotCreateALink() throws Exception {
		mockMvc.perform(post("/api/rooms/" + room.getId() + "/invites")
						.with(signedInAs(eddie))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"role\": \"VIEWER\"}"))
				.andExpect(status().isForbidden());
	}

	@Test
	void nonMemberCannotCreateALink() throws Exception {
		mockMvc.perform(post("/api/rooms/" + room.getId() + "/invites")
						.with(signedInAs(nora))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"role\": \"EDITOR\"}"))
				.andExpect(status().isNotFound());
	}

	@Test
	void linkCannotMakeSomeoneAnOwner() throws Exception {
		mockMvc.perform(post("/api/rooms/" + room.getId() + "/invites")
						.with(signedInAs(olivia))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"role\": \"OWNER\"}"))
				.andExpect(status().isBadRequest());
	}

	// ---- Previewing ----

	@Test
	void previewShowsTheRoomWithoutJoiningIt() throws Exception {
		String token = saveInvite(RoomRole.EDITOR, Instant.now());

		mockMvc.perform(get("/api/invites/" + token).with(signedInAs(nora)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.roomName").value("Biology Midterm"))
				.andExpect(jsonPath("$.invitedByName").value("Olivia Owner"))
				.andExpect(jsonPath("$.role").value("EDITOR"))
				.andExpect(jsonPath("$.memberNames.length()").value(2));

		assertThat(roomMemberRepository.existsByRoomIdAndProfileId(room.getId(), nora.getId())).isFalse();
	}

	@Test
	void signedOutVisitorCannotUseALink() throws Exception {
		String token = saveInvite(RoomRole.EDITOR, Instant.now());

		mockMvc.perform(get("/api/invites/" + token)).andExpect(status().isUnauthorized());
		mockMvc.perform(post("/api/invites/" + token + "/accept")).andExpect(status().isUnauthorized());
	}

	// ---- Links that don't work ----

	@Test
	void unknownLinkIsNotFound() throws Exception {
		mockMvc.perform(get("/api/invites/made-up-token").with(signedInAs(nora)))
				.andExpect(status().isNotFound());
		mockMvc.perform(post("/api/invites/made-up-token/accept").with(signedInAs(nora)))
				.andExpect(status().isNotFound());
	}

	@Test
	void expiredLinkIsRejected() throws Exception {
		// Created one lifetime and one minute ago, so it expired a minute ago.
		Instant createdAt = Instant.now().minus(RoomInvite.LIFETIME).minus(Duration.ofMinutes(1));
		String token = saveInvite(RoomRole.EDITOR, createdAt);

		mockMvc.perform(get("/api/invites/" + token).with(signedInAs(nora)))
				.andExpect(status().isGone());
		mockMvc.perform(post("/api/invites/" + token + "/accept").with(signedInAs(nora)))
				.andExpect(status().isGone());

		assertThat(roomMemberRepository.existsByRoomIdAndProfileId(room.getId(), nora.getId())).isFalse();
	}

	@Test
	void fullRoomRejectsPeopleWithALink() throws Exception {
		String token = saveInvite(RoomRole.EDITOR, Instant.now());
		// The room starts with 2 members.
		for (int number = 3; number <= RoomService.MAX_MEMBERS_PER_ROOM; number++) {
			Profile extraUser = profileRepository.save(new Profile("sub-extra-" + number, "extra_" + number, "Extra " + number));
			roomMemberRepository.save(new RoomMember(room.getId(), extraUser.getId(), RoomRole.VIEWER));
		}

		mockMvc.perform(post("/api/invites/" + token + "/accept").with(signedInAs(nora)))
				.andExpect(status().isConflict());
	}

	// ---- Existing and removed members ----

	@Test
	void joiningTwiceKeepsOneMembership() throws Exception {
		String token = saveInvite(RoomRole.EDITOR, Instant.now());

		mockMvc.perform(post("/api/invites/" + token + "/accept").with(signedInAs(nora)))
				.andExpect(status().isOk());
		mockMvc.perform(post("/api/invites/" + token + "/accept").with(signedInAs(nora)))
				.andExpect(status().isOk());

		assertThat(roomMemberRepository.countByRoomId(room.getId())).isEqualTo(3);
	}

	@Test
	void linkDoesNotChangeAnExistingMembersRole() throws Exception {
		String token = saveInvite(RoomRole.VIEWER, Instant.now());

		mockMvc.perform(post("/api/invites/" + token + "/accept").with(signedInAs(eddie)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.myRole").value("EDITOR"));

		Optional<RoomMember> membership = roomMemberRepository.findByRoomIdAndProfileId(room.getId(), eddie.getId());
		assertThat(membership.get().getRole()).isEqualTo(RoomRole.EDITOR);
	}

	@Test
	void removedMemberCannotRejoinWithAnOldLink() throws Exception {
		String token = saveInvite(RoomRole.EDITOR, Instant.now());

		mockMvc.perform(delete("/api/rooms/" + room.getId() + "/members/" + eddie.getId())
						.with(signedInAs(olivia)))
				.andExpect(status().isNoContent());

		mockMvc.perform(post("/api/invites/" + token + "/accept").with(signedInAs(eddie)))
				.andExpect(status().isNotFound());
	}

	@Test
	void linkStillWorksAfterSomeoneLeavesOnTheirOwn() throws Exception {
		String token = saveInvite(RoomRole.EDITOR, Instant.now());

		mockMvc.perform(delete("/api/rooms/" + room.getId() + "/members/" + eddie.getId())
						.with(signedInAs(eddie)))
				.andExpect(status().isNoContent());

		mockMvc.perform(post("/api/invites/" + token + "/accept").with(signedInAs(nora)))
				.andExpect(status().isOk());
	}

	/** Saves an invite from Olivia straight to the database and returns the token for its link. */
	private String saveInvite(RoomRole role, Instant createdAt) {
		String token = InviteTokens.generate();
		String tokenHash = InviteTokens.hash(token);
		roomInviteRepository.save(new RoomInvite(room.getId(), olivia.getId(), tokenHash, role, createdAt));
		return token;
	}

	/** Sends the request with an access token for this user, as the web app would. */
	private static JwtRequestPostProcessor signedInAs(Profile profile) {
		return jwt().jwt(token -> token.subject(profile.getCognitoSub()));
	}

}
