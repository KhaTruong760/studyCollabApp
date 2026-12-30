package com.studycollab.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.studycollab.LocalStackConfiguration;
import com.studycollab.TestcontainersConfiguration;
import com.studycollab.identity.Profile;
import com.studycollab.identity.ProfileRepository;
import com.studycollab.materials.DocumentVersion;
import com.studycollab.materials.DocumentVersionRepository;
import com.studycollab.materials.MaterialRepository;
import com.studycollab.materials.MaterialStorage;
import com.studycollab.rooms.Room;
import com.studycollab.rooms.RoomMember;
import com.studycollab.rooms.RoomMemberRepository;
import com.studycollab.rooms.RoomRepository;
import com.studycollab.rooms.RoomRole;

import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;

/**
 * Uploads files to a real (LocalStack) S3 and checks how they become documents.
 *
 * Every test starts with Eddie as an editor and Vera as a viewer in a room, and Nora outside it.
 */
@Import({ TestcontainersConfiguration.class, LocalStackConfiguration.class })
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("api")
class FinalizeUploadIntegrationTests {

	private static final String FILE_CONTENT = "pretend this is a PDF";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private S3Client s3Client;

	@Autowired
	private ProfileRepository profileRepository;

	@Autowired
	private RoomRepository roomRepository;

	@Autowired
	private RoomMemberRepository roomMemberRepository;

	@Autowired
	private MaterialRepository materialRepository;

	@Autowired
	private DocumentVersionRepository documentVersionRepository;

	@Value("${app.aws.materials-bucket}")
	private String bucket;

	private Profile eddie;
	private Profile vera;
	private Profile nora;
	private Room room;

	@BeforeEach
	void createUsersARoomAndABucket() {
		roomMemberRepository.deleteAll();
		roomRepository.deleteAll();
		profileRepository.deleteAll();

		eddie = profileRepository.save(new Profile("sub-eddie", "eddie", "Eddie Editor"));
		vera = profileRepository.save(new Profile("sub-vera", "vera", "Vera Viewer"));
		nora = profileRepository.save(new Profile("sub-nora", "nora", "Nora Nonmember"));

		room = roomRepository.save(new Room("Biology Midterm"));
		roomMemberRepository.save(new RoomMember(room.getId(), eddie.getId(), RoomRole.EDITOR));
		roomMemberRepository.save(new RoomMember(room.getId(), vera.getId(), RoomRole.VIEWER));

		// Creating a bucket we already own changes nothing in us-east-1, so this can run before every test.
		s3Client.createBucket(request -> request.bucket(bucket));
	}

	// ---- Successful uploads ----

	@Test
	void uploadedFileBecomesADocument() throws Exception {
		String uploadId = uploadFile(eddie);

		finalizeUpload(eddie, room, uploadId, "  Chapter 1  ")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.title").value("Chapter 1"))
				.andExpect(jsonPath("$.latestVersion.versionNumber").value(1))
				.andExpect(jsonPath("$.latestVersion.contentType").value("application/pdf"))
				.andExpect(jsonPath("$.latestVersion.sizeBytes").value(FILE_CONTENT.length()))
				.andExpect(jsonPath("$.latestVersion.processingStatus").value("PROCESSING"));

		assertThat(materialRepository.findByRoomIdOrderByCreatedAtDesc(room.getId())).hasSize(1);
		List<DocumentVersion> versions = documentVersionRepository.findAll();
		assertThat(versions).hasSize(1);
		assertThat(versions.get(0).getChecksumSha256()).isEqualTo(calculateSha256(FILE_CONTENT));
		assertThat(versions.get(0).getUploadedBy()).isEqualTo(eddie.getId());
	}

	@Test
	void finalizingTwiceReturnsTheSameDocument() throws Exception {
		String uploadId = uploadFile(eddie);

		String firstResponse = finalizeUpload(eddie, room, uploadId, "Chapter 1")
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		String materialId = JsonPath.read(firstResponse, "$.id");

		finalizeUpload(eddie, room, uploadId, "Chapter 1")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(materialId));

		assertThat(materialRepository.count()).isEqualTo(1);
		assertThat(documentVersionRepository.count()).isEqualTo(1);
	}

	// ---- Who can finalize ----

	@Test
	void viewerCannotFinalize() throws Exception {
		String uploadId = uploadFile(eddie);

		finalizeUpload(vera, room, uploadId, "Chapter 1").andExpect(status().isForbidden());
		assertThat(materialRepository.count()).isZero();
	}

	@Test
	void nonMemberCannotFinalize() throws Exception {
		String uploadId = uploadFile(eddie);

		finalizeUpload(nora, room, uploadId, "Chapter 1").andExpect(status().isNotFound());
		assertThat(materialRepository.count()).isZero();
	}

	@Test
	void uploadCannotBeAddedToAnotherRoom() throws Exception {
		String uploadId = uploadFile(eddie);
		Room otherRoom = roomRepository.save(new Room("Chemistry"));
		roomMemberRepository.save(new RoomMember(otherRoom.getId(), eddie.getId(), RoomRole.EDITOR));

		finalizeUpload(eddie, otherRoom, uploadId, "Chapter 1").andExpect(status().isConflict());
		assertThat(materialRepository.count()).isZero();
	}

	// ---- Uploads that can't be finalized ----

	@Test
	void fileThatNeverArrivedIsRejected() throws Exception {
		String uploadId = UUID.randomUUID().toString();

		finalizeUpload(eddie, room, uploadId, "Chapter 1").andExpect(status().isConflict());
		assertThat(materialRepository.count()).isZero();
	}

	@Test
	void fileOfAForbiddenTypeIsRejected() throws Exception {
		// Our links don't allow this, so put the file in the bucket directly.
		UUID uploadId = UUID.randomUUID();
		String storageKey = MaterialStorage.buildStorageKey(room.getId(), uploadId);
		s3Client.putObject(
				request -> request.bucket(bucket).key(storageKey).contentType("text/html"),
				RequestBody.fromString("<script></script>"));

		finalizeUpload(eddie, room, uploadId.toString(), "Chapter 1").andExpect(status().isBadRequest());
		assertThat(materialRepository.count()).isZero();
	}

	@Test
	void titleMustNotBeEmptyOrTooLong() throws Exception {
		String uploadId = uploadFile(eddie);

		finalizeUpload(eddie, room, uploadId, "   ").andExpect(status().isBadRequest());
		finalizeUpload(eddie, room, uploadId, "a".repeat(201)).andExpect(status().isBadRequest());
		finalizeUpload(eddie, room, uploadId, "a".repeat(200)).andExpect(status().isOk());
	}

	// ---- Helpers ----

	/** Does what the web app does: asks for a link, then sends the file to it. Returns the upload ID. */
	private String uploadFile(Profile profile) throws Exception {
		String body = """
				{"contentType": "application/pdf", "sizeBytes": %d, "checksumSha256": "%s"}
				""".formatted(FILE_CONTENT.length(), calculateSha256(FILE_CONTENT));
		String response = mockMvc.perform(post("/api/rooms/" + room.getId() + "/uploads")
						.with(signedInAs(profile))
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();

		String uploadUrl = JsonPath.read(response, "$.uploadUrl");
		Map<String, String> uploadHeaders = JsonPath.read(response, "$.uploadHeaders");
		HttpRequest.Builder uploadRequest = HttpRequest.newBuilder(URI.create(uploadUrl))
				.PUT(HttpRequest.BodyPublishers.ofString(FILE_CONTENT));
		for (Map.Entry<String, String> header : uploadHeaders.entrySet()) {
			uploadRequest.header(header.getKey(), header.getValue());
		}

		try (HttpClient httpClient = HttpClient.newHttpClient()) {
			HttpResponse<String> uploadResponse = httpClient.send(uploadRequest.build(), HttpResponse.BodyHandlers.ofString());
			assertThat(uploadResponse.statusCode()).isEqualTo(200);
		}

		return JsonPath.read(response, "$.uploadId");
	}

	private ResultActions finalizeUpload(Profile profile, Room targetRoom, String uploadId, String title) throws Exception {
		return mockMvc.perform(post("/api/rooms/" + targetRoom.getId() + "/uploads/" + uploadId + "/finalize")
				.with(signedInAs(profile))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"title\": \"" + title + "\"}"));
	}

	private static String calculateSha256(String text) throws Exception {
		MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
		byte[] hash = sha256.digest(text.getBytes(StandardCharsets.UTF_8));
		return HexFormat.of().formatHex(hash);
	}

	/** Sends the request with an access token for this user, as the web app would. */
	private static JwtRequestPostProcessor signedInAs(Profile profile) {
		return jwt().jwt(token -> token.subject(profile.getCognitoSub()));
	}

}
