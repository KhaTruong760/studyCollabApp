package com.studycollab.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Base64;
import java.util.HexFormat;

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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.util.UriComponentsBuilder;

import com.jayway.jsonpath.JsonPath;
import com.studycollab.TestcontainersConfiguration;
import com.studycollab.identity.Profile;
import com.studycollab.identity.ProfileRepository;
import com.studycollab.materials.MaterialUploadService;
import com.studycollab.rooms.Room;
import com.studycollab.rooms.RoomMember;
import com.studycollab.rooms.RoomMemberRepository;
import com.studycollab.rooms.RoomRepository;
import com.studycollab.rooms.RoomRole;

/**
 * Checks who can get an upload link, and for which files. Signing a link needs no connection to S3,
 * so these tests don't upload anything.
 *
 * Every test starts with Olivia owning a room, Eddie as an editor, Vera as a viewer, and Nora outside it.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("api")
class MaterialUploadIntegrationTests {

	private static final String CHECKSUM = "ab".repeat(32);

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

	// ---- Who can upload ----

	@Test
	void ownerCanGetAnUploadLink() throws Exception {
		requestUpload(olivia, "application/pdf", 1000, CHECKSUM).andExpect(status().isCreated());
	}

	@Test
	void editorGetsALinkForTheirRoom() throws Exception {
		String response = requestUpload(eddie, "application/pdf", 1000, CHECKSUM)
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.expiresAt").isString())
				.andReturn().getResponse().getContentAsString();

		String uploadId = JsonPath.read(response, "$.uploadId");
		String uploadUrl = JsonPath.read(response, "$.uploadUrl");
		assertThat(uploadUrl).contains("/rooms/" + room.getId() + "/uploads/" + uploadId + "?");
	}

	@Test
	void viewerCannotUpload() throws Exception {
		requestUpload(vera, "application/pdf", 1000, CHECKSUM).andExpect(status().isForbidden());
	}

	@Test
	void nonMemberCannotUpload() throws Exception {
		requestUpload(nora, "application/pdf", 1000, CHECKSUM).andExpect(status().isNotFound());
	}

	@Test
	void signedOutVisitorCannotUpload() throws Exception {
		mockMvc.perform(post("/api/rooms/" + room.getId() + "/uploads")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{}"))
				.andExpect(status().isUnauthorized());
	}

	// ---- What the link allows ----

	@Test
	void linkOnlyWorksForTheDescribedFile() throws Exception {
		String checksumBase64 = Base64.getEncoder().encodeToString(HexFormat.of().parseHex(CHECKSUM));

		String response = requestUpload(eddie, "image/png", 1000, CHECKSUM)
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.uploadHeaders['content-type']").value("image/png"))
				.andExpect(jsonPath("$.uploadHeaders['x-amz-checksum-sha256']").value(checksumBase64))
				// Browsers refuse to let a page set these, so the web app must not be told to.
				.andExpect(jsonPath("$.uploadHeaders['host']").doesNotExist())
				.andExpect(jsonPath("$.uploadHeaders['content-length']").doesNotExist())
				.andReturn().getResponse().getContentAsString();

		// S3 rejects an upload if any header in this list differs from what we signed.
		String uploadUrl = JsonPath.read(response, "$.uploadUrl");
		String signedHeaders = UriComponentsBuilder.fromUriString(uploadUrl).build()
				.getQueryParams().getFirst("X-Amz-SignedHeaders");
		assertThat(signedHeaders).contains("content-type", "content-length", "x-amz-checksum-sha256");
	}

	// ---- Files we don't accept ----

	@Test
	void otherFileTypesAreRejected() throws Exception {
		requestUpload(eddie, "text/html", 1000, CHECKSUM).andExpect(status().isBadRequest());
	}

	@Test
	void emptyFileIsRejected() throws Exception {
		requestUpload(eddie, "application/pdf", 0, CHECKSUM).andExpect(status().isBadRequest());
	}

	@Test
	void largestAllowedFileIsAcceptedButNotOneByteMore() throws Exception {
		long maximumSize = MaterialUploadService.MAX_FILE_SIZE_BYTES;

		requestUpload(eddie, "application/pdf", maximumSize, CHECKSUM).andExpect(status().isCreated());
		requestUpload(eddie, "application/pdf", maximumSize + 1, CHECKSUM).andExpect(status().isBadRequest());
	}

	@Test
	void malformedChecksumIsRejected() throws Exception {
		requestUpload(eddie, "application/pdf", 1000, "not-a-checksum").andExpect(status().isBadRequest());
	}

	@Test
	void missingFieldsAreRejected() throws Exception {
		mockMvc.perform(post("/api/rooms/" + room.getId() + "/uploads")
						.with(signedInAs(eddie))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{}"))
				.andExpect(status().isBadRequest());
	}

	private ResultActions requestUpload(Profile profile, String contentType, long sizeBytes, String checksum) throws Exception {
		String body = """
				{"contentType": "%s", "sizeBytes": %d, "checksumSha256": "%s"}
				""".formatted(contentType, sizeBytes, checksum);
		return mockMvc.perform(post("/api/rooms/" + room.getId() + "/uploads")
				.with(signedInAs(profile))
				.contentType(MediaType.APPLICATION_JSON)
				.content(body));
	}

	/** Sends the request with an access token for this user, as the web app would. */
	private static JwtRequestPostProcessor signedInAs(Profile profile) {
		return jwt().jwt(token -> token.subject(profile.getCognitoSub()));
	}

}
