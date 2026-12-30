package com.studycollab.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;
import com.studycollab.LocalStackConfiguration;
import com.studycollab.TestcontainersConfiguration;
import com.studycollab.identity.Profile;
import com.studycollab.identity.ProfileRepository;
import com.studycollab.materials.DocumentVersion;
import com.studycollab.materials.DocumentVersionRepository;
import com.studycollab.materials.Material;
import com.studycollab.materials.MaterialRepository;
import com.studycollab.rooms.Room;
import com.studycollab.rooms.RoomMember;
import com.studycollab.rooms.RoomMemberRepository;
import com.studycollab.rooms.RoomRepository;
import com.studycollab.rooms.RoomRole;

import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;

/**
 * Checks listing and downloading documents, with the files in a real (LocalStack) S3.
 *
 * Every test starts with Vera as a viewer in a room, and Nora outside it.
 */
@Import({ TestcontainersConfiguration.class, LocalStackConfiguration.class })
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("api")
class MaterialIntegrationTests {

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

	private Profile vera;
	private Profile nora;
	private Room room;

	@BeforeEach
	void createUsersARoomAndABucket() {
		roomMemberRepository.deleteAll();
		roomRepository.deleteAll();
		profileRepository.deleteAll();

		vera = profileRepository.save(new Profile("sub-vera", "vera", "Vera Viewer"));
		nora = profileRepository.save(new Profile("sub-nora", "nora", "Nora Nonmember"));
		room = roomRepository.save(new Room("Biology Midterm"));
		roomMemberRepository.save(new RoomMember(room.getId(), vera.getId(), RoomRole.VIEWER));

		// Creating a bucket we already own changes nothing in us-east-1, so this can run before every test.
		s3Client.createBucket(request -> request.bucket(bucket));
	}

	// ---- Listing ----

	@Test
	void newRoomHasNoDocuments() throws Exception {
		mockMvc.perform(get("/api/rooms/" + room.getId() + "/materials").with(signedInAs(vera)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(0));
	}

	@Test
	void listShowsNewestDocumentFirstWithItsLatestVersion() throws Exception {
		Material olderMaterial = saveMaterial(room, "Chapter 1");
		saveVersion(olderMaterial, 1, "old file");
		DocumentVersion replacedFile = saveVersion(olderMaterial, 2, "new file");
		Material newerMaterial = saveMaterial(room, "Chapter 2");
		saveVersion(newerMaterial, 1, "another file");

		mockMvc.perform(get("/api/rooms/" + room.getId() + "/materials").with(signedInAs(vera)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2))
				.andExpect(jsonPath("$[0].title").value("Chapter 2"))
				.andExpect(jsonPath("$[1].title").value("Chapter 1"))
				.andExpect(jsonPath("$[1].latestVersion.versionNumber").value(2))
				.andExpect(jsonPath("$[1].latestVersion.id").value(replacedFile.getId().toString()));
	}

	@Test
	void listLeavesOutDocumentsFromOtherRooms() throws Exception {
		Room otherRoom = roomRepository.save(new Room("Chemistry"));
		saveVersion(saveMaterial(otherRoom, "Secret notes"), 1, "secret");

		mockMvc.perform(get("/api/rooms/" + room.getId() + "/materials").with(signedInAs(vera)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(0));
	}

	@Test
	void nonMemberCannotListDocuments() throws Exception {
		mockMvc.perform(get("/api/rooms/" + room.getId() + "/materials").with(signedInAs(nora)))
				.andExpect(status().isNotFound());
	}

	// ---- Downloading ----

	@Test
	void viewerCanDownloadTheLatestVersion() throws Exception {
		Material material = saveMaterial(room, "Chapter 1");
		saveVersion(material, 1, "old file");
		DocumentVersion latestVersion = saveVersion(material, 2, "new file");

		String response = mockMvc.perform(get(downloadLinkPath(room, material.getId())).with(signedInAs(vera)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.versionId").value(latestVersion.getId().toString()))
				.andExpect(jsonPath("$.expiresAt").isString())
				.andReturn().getResponse().getContentAsString();
		String url = JsonPath.read(response, "$.url");

		// Like a browser opening the link: no access token, only the signature in the URL.
		try (HttpClient httpClient = HttpClient.newHttpClient()) {
			HttpRequest request = HttpRequest.newBuilder(URI.create(url)).build();
			HttpResponse<String> download = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
			assertThat(download.statusCode()).isEqualTo(200);
			assertThat(download.body()).isEqualTo("new file");
			assertThat(download.headers().firstValue("Content-Type")).contains("application/pdf");
		}
	}

	@Test
	void nonMemberCannotGetADownloadLink() throws Exception {
		Material material = saveMaterial(room, "Chapter 1");
		saveVersion(material, 1, "file");

		mockMvc.perform(get(downloadLinkPath(room, material.getId())).with(signedInAs(nora)))
				.andExpect(status().isNotFound());
	}

	@Test
	void memberCannotReachAnotherRoomsDocumentThroughTheirOwnRoom() throws Exception {
		Room otherRoom = roomRepository.save(new Room("Chemistry"));
		Material secretMaterial = saveMaterial(otherRoom, "Secret notes");
		saveVersion(secretMaterial, 1, "secret");

		mockMvc.perform(get(downloadLinkPath(room, secretMaterial.getId())).with(signedInAs(vera)))
				.andExpect(status().isNotFound());
	}

	@Test
	void unknownDocumentIsNotFound() throws Exception {
		mockMvc.perform(get(downloadLinkPath(room, UUID.randomUUID())).with(signedInAs(vera)))
				.andExpect(status().isNotFound());
	}

	@Test
	void signedOutVisitorCannotReadDocuments() throws Exception {
		mockMvc.perform(get("/api/rooms/" + room.getId() + "/materials"))
				.andExpect(status().isUnauthorized());
		mockMvc.perform(get(downloadLinkPath(room, UUID.randomUUID())))
				.andExpect(status().isUnauthorized());
	}

	// ---- Helpers ----

	private Material saveMaterial(Room targetRoom, String title) {
		return materialRepository.save(new Material(targetRoom.getId(), title, null));
	}

	/** Puts a file in the bucket and saves the version that points at it. */
	private DocumentVersion saveVersion(Material material, int versionNumber, String fileContent) {
		String storageKey = "test-files/" + UUID.randomUUID();
		s3Client.putObject(
				request -> request.bucket(bucket).key(storageKey).contentType("application/pdf"),
				RequestBody.fromString(fileContent));

		String checksum = "ab".repeat(32);
		return documentVersionRepository.save(new DocumentVersion(
				material.getId(), versionNumber, storageKey, "application/pdf", fileContent.length(), checksum, null));
	}

	private static String downloadLinkPath(Room targetRoom, UUID materialId) {
		return "/api/rooms/" + targetRoom.getId() + "/materials/" + materialId + "/download-link";
	}

	/** Sends the request with an access token for this user, as the web app would. */
	private static JwtRequestPostProcessor signedInAs(Profile profile) {
		return jwt().jwt(token -> token.subject(profile.getCognitoSub()));
	}

}
