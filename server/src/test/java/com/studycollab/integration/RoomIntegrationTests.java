package com.studycollab.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

import com.studycollab.TestcontainersConfiguration;
import com.studycollab.identity.Profile;
import com.studycollab.identity.ProfileRepository;
import com.studycollab.rooms.Room;
import com.studycollab.rooms.RoomMember;
import com.studycollab.rooms.RoomMemberRepository;
import com.studycollab.rooms.RoomRepository;
import com.studycollab.rooms.RoomRole;
import com.studycollab.rooms.RoomService;

/**
 * Checks the room endpoints and their permission rules against a real Postgres.
 *
 * Every test starts with four users: Olivia owns a room, Eddie is an editor in it, Vera is a viewer,
 * and Nora is not a member. Rooms and members are saved straight to the database, so each test
 * only calls the endpoint it is about.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("api")
class RoomIntegrationTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ProfileRepository profileRepository;

	@Autowired
	private RoomRepository roomRepository;

	@Autowired
	private RoomMemberRepository roomMemberRepository;

	private Profile olivia;
	private Profile eddie;
	private Profile vera;
	private Profile nora;
	private Room room;

	@BeforeEach
	void createUsersAndARoom() {
		roomMemberRepository.deleteAll();
		roomRepository.deleteAll();
		profileRepository.deleteAll();

		olivia = profileRepository.save(new Profile("sub-olivia", "olivia", "Olivia Owner"));
		eddie = profileRepository.save(new Profile("sub-eddie", "eddie", "Eddie Editor"));
		vera = profileRepository.save(new Profile("sub-vera", "vera", "Vera Viewer"));
		nora = profileRepository.save(new Profile("sub-nora", "nora", "Nora Nonmember"));

		room = roomRepository.save(new Room("Biology Midterm"));
		roomMemberRepository.save(new RoomMember(room.getId(), olivia.getId(), RoomRole.OWNER));
		roomMemberRepository.save(new RoomMember(room.getId(), eddie.getId(), RoomRole.EDITOR));
		roomMemberRepository.save(new RoomMember(room.getId(), vera.getId(), RoomRole.VIEWER));
	}

	// ---- Creating and listing rooms ----

	@Test
	void creatingARoomMakesTheCreatorItsOwner() throws Exception {
		mockMvc.perform(post("/api/rooms")
						.with(signedInAs(nora))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"name\": \"  Chemistry Final  \"}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.name").value("Chemistry Final"))
				.andExpect(jsonPath("$.myRole").value("OWNER"))
				.andExpect(jsonPath("$.members.length()").value(1))
				.andExpect(jsonPath("$.members[0].handle").value("nora"))
				.andExpect(jsonPath("$.members[0].role").value("OWNER"));
	}

	@Test
	void roomNameCannotBeBlank() throws Exception {
		mockMvc.perform(post("/api/rooms")
						.with(signedInAs(nora))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"name\": \"   \"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("Enter a room name"));
	}

	@Test
	void roomNameCannotBeLongerThan80Characters() throws Exception {
		String longName = "a".repeat(81);

		mockMvc.perform(post("/api/rooms")
						.with(signedInAs(nora))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"name\": \"" + longName + "\"}"))
				.andExpect(status().isBadRequest());
	}

	@Test
	void userWithoutAProfileCannotCreateARoom() throws Exception {
		mockMvc.perform(post("/api/rooms")
						.with(jwt().jwt(token -> token.subject("sub-without-profile")))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"name\": \"Physics\"}"))
				.andExpect(status().isForbidden());
	}

	@Test
	void roomListShowsOnlyMyRoomsWithMyRole() throws Exception {
		mockMvc.perform(get("/api/rooms").with(signedInAs(vera)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].name").value("Biology Midterm"))
				.andExpect(jsonPath("$[0].myRole").value("VIEWER"));

		mockMvc.perform(get("/api/rooms").with(signedInAs(nora)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(0));
	}

	// ---- Seeing a room ----

	@Test
	void viewerCanSeeTheRoomAndItsMembersOwnerFirst() throws Exception {
		mockMvc.perform(get("/api/rooms/" + room.getId()).with(signedInAs(vera)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.myRole").value("VIEWER"))
				.andExpect(jsonPath("$.members.length()").value(3))
				.andExpect(jsonPath("$.members[0].handle").value("olivia"))
				.andExpect(jsonPath("$.members[0].role").value("OWNER"));
	}

	@Test
	void nonMemberGetsNotFound() throws Exception {
		mockMvc.perform(get("/api/rooms/" + room.getId()).with(signedInAs(nora)))
				.andExpect(status().isNotFound());
	}

	@Test
	void roomIdThatIsNotAUuidIsRejected() throws Exception {
		mockMvc.perform(get("/api/rooms/not-a-uuid").with(signedInAs(olivia)))
				.andExpect(status().isBadRequest());
	}

	// ---- Renaming ----

	@Test
	void ownerCanRenameTheRoom() throws Exception {
		mockMvc.perform(patch("/api/rooms/" + room.getId())
						.with(signedInAs(olivia))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"name\": \"Biology Final\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("Biology Final"));
	}

	@Test
	void editorCannotRenameTheRoom() throws Exception {
		mockMvc.perform(patch("/api/rooms/" + room.getId())
						.with(signedInAs(eddie))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"name\": \"Hijacked\"}"))
				.andExpect(status().isForbidden());
	}

	// ---- Adding members ----

	@Test
	void ownerCanAddAMemberByHandle() throws Exception {
		mockMvc.perform(post("/api/rooms/" + room.getId() + "/members")
						.with(signedInAs(olivia))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"handle\": \"@Nora\", \"role\": \"EDITOR\"}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.userId").value(nora.getId().toString()))
				.andExpect(jsonPath("$.role").value("EDITOR"));

		mockMvc.perform(get("/api/rooms/" + room.getId()).with(signedInAs(nora)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.myRole").value("EDITOR"));
	}

	@Test
	void addingSomeoneWhoIsAlreadyAMemberIsAConflict() throws Exception {
		mockMvc.perform(post("/api/rooms/" + room.getId() + "/members")
						.with(signedInAs(olivia))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"handle\": \"eddie\", \"role\": \"VIEWER\"}"))
				.andExpect(status().isConflict());
	}

	@Test
	void addingAnUnknownHandleIsNotFound() throws Exception {
		mockMvc.perform(post("/api/rooms/" + room.getId() + "/members")
						.with(signedInAs(olivia))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"handle\": \"nobody_here\", \"role\": \"VIEWER\"}"))
				.andExpect(status().isNotFound());
	}

	@Test
	void secondOwnerCannotBeAdded() throws Exception {
		mockMvc.perform(post("/api/rooms/" + room.getId() + "/members")
						.with(signedInAs(olivia))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"handle\": \"nora\", \"role\": \"OWNER\"}"))
				.andExpect(status().isBadRequest());
	}

	@Test
	void unknownRoleIsRejected() throws Exception {
		mockMvc.perform(post("/api/rooms/" + room.getId() + "/members")
						.with(signedInAs(olivia))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"handle\": \"nora\", \"role\": \"ADMIN\"}"))
				.andExpect(status().isBadRequest());
	}

	@Test
	void editorCannotAddMembers() throws Exception {
		mockMvc.perform(post("/api/rooms/" + room.getId() + "/members")
						.with(signedInAs(eddie))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"handle\": \"nora\", \"role\": \"VIEWER\"}"))
				.andExpect(status().isForbidden());
	}

	@Test
	void nonMemberCannotAddThemselves() throws Exception {
		mockMvc.perform(post("/api/rooms/" + room.getId() + "/members")
						.with(signedInAs(nora))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"handle\": \"nora\", \"role\": \"EDITOR\"}"))
				.andExpect(status().isNotFound());
	}

	@Test
	void roomCanBeFilledUpToTheLimit() throws Exception {
		// The room starts with 3 members. Add 6 more to reach 9, so there is room for exactly one more.
		addExtraMembers(6);

		mockMvc.perform(post("/api/rooms/" + room.getId() + "/members")
						.with(signedInAs(olivia))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"handle\": \"nora\", \"role\": \"VIEWER\"}"))
				.andExpect(status().isCreated());

		assertThat(roomMemberRepository.countByRoomId(room.getId())).isEqualTo(RoomService.MAX_MEMBERS_PER_ROOM);
	}

	@Test
	void fullRoomRejectsNewMembers() throws Exception {
		// The room starts with 3 members. Add 7 more to fill it.
		addExtraMembers(7);

		mockMvc.perform(post("/api/rooms/" + room.getId() + "/members")
						.with(signedInAs(olivia))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"handle\": \"nora\", \"role\": \"VIEWER\"}"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.message").value("This room is full. A room can have at most 10 members"));
	}

	// ---- Changing roles ----

	@Test
	void ownerCanChangeAMembersRole() throws Exception {
		mockMvc.perform(put("/api/rooms/" + room.getId() + "/members/" + vera.getId() + "/role")
						.with(signedInAs(olivia))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"role\": \"EDITOR\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.role").value("EDITOR"));
	}

	@Test
	void ownersOwnRoleCannotBeChanged() throws Exception {
		mockMvc.perform(put("/api/rooms/" + room.getId() + "/members/" + olivia.getId() + "/role")
						.with(signedInAs(olivia))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"role\": \"VIEWER\"}"))
				.andExpect(status().isBadRequest());
	}

	@Test
	void editorCannotPromoteThemselves() throws Exception {
		mockMvc.perform(put("/api/rooms/" + room.getId() + "/members/" + eddie.getId() + "/role")
						.with(signedInAs(eddie))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"role\": \"EDITOR\"}"))
				.andExpect(status().isForbidden());
	}

	// ---- Removing members and leaving ----

	@Test
	void ownerCanRemoveAMemberWhoThenLosesAccess() throws Exception {
		mockMvc.perform(delete("/api/rooms/" + room.getId() + "/members/" + eddie.getId())
						.with(signedInAs(olivia)))
				.andExpect(status().isNoContent());

		mockMvc.perform(get("/api/rooms/" + room.getId()).with(signedInAs(eddie)))
				.andExpect(status().isNotFound());
	}

	@Test
	void viewerCanLeaveTheRoom() throws Exception {
		mockMvc.perform(delete("/api/rooms/" + room.getId() + "/members/" + vera.getId())
						.with(signedInAs(vera)))
				.andExpect(status().isNoContent());

		assertThat(roomMemberRepository.existsByRoomIdAndProfileId(room.getId(), vera.getId())).isFalse();
	}

	@Test
	void viewerCannotRemoveSomeoneElse() throws Exception {
		mockMvc.perform(delete("/api/rooms/" + room.getId() + "/members/" + eddie.getId())
						.with(signedInAs(vera)))
				.andExpect(status().isForbidden());
	}

	@Test
	void ownerCannotLeave() throws Exception {
		mockMvc.perform(delete("/api/rooms/" + room.getId() + "/members/" + olivia.getId())
						.with(signedInAs(olivia)))
				.andExpect(status().isBadRequest());
	}

	/** Saves this many new users straight into the room as viewers. */
	private void addExtraMembers(int count) {
		for (int number = 1; number <= count; number++) {
			Profile extraUser = profileRepository.save(new Profile("sub-extra-" + number, "extra_" + number, "Extra " + number));
			roomMemberRepository.save(new RoomMember(room.getId(), extraUser.getId(), RoomRole.VIEWER));
		}
	}

	/** Sends the request with an access token for this user, as the web app would. */
	private static JwtRequestPostProcessor signedInAs(Profile profile) {
		return jwt().jwt(token -> token.subject(profile.getCognitoSub()));
	}

}
