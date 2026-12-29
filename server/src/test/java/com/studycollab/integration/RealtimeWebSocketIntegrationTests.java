package com.studycollab.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import com.studycollab.TestcontainersConfiguration;
import com.studycollab.identity.Profile;
import com.studycollab.identity.ProfileRepository;
import com.studycollab.rooms.Room;
import com.studycollab.rooms.RoomMember;
import com.studycollab.rooms.RoomMemberRepository;
import com.studycollab.rooms.RoomRepository;
import com.studycollab.rooms.RoomRole;
import com.studycollab.rooms.RoomService;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Starts the server with the realtime profile and connects real WebSocket clients to it,
 * the same way two browsers would.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("realtime")
class RealtimeWebSocketIntegrationTests {

	private static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();

	/** The test decoder below accepts tokens that start with this, followed by the user's Cognito ID. */
	private static final String TEST_TOKEN_PREFIX = "token-for-";

	@LocalServerPort
	private int port;

	/** Stands in for Cognito. The real token checks are covered by CognitoAccessTokenValidatorTests. */
	@MockitoBean
	private JwtDecoder jwtDecoder;

	@Autowired
	private ProfileRepository profileRepository;

	@Autowired
	private RoomRepository roomRepository;

	@Autowired
	private RoomMemberRepository roomMemberRepository;

	@Autowired
	private RoomService roomService;

	private Profile alice;
	private Profile bob;
	private Profile vera;
	private Profile nora;
	private Room room;

	/** Alice owns the room, Bob is an editor, Vera is a viewer, and Nora is not a member. */
	@BeforeEach
	void createUsersAndARoom() {
		when(jwtDecoder.decode(anyString())).thenAnswer(invocation -> decodeTestToken(invocation.getArgument(0)));

		roomMemberRepository.deleteAll();
		roomRepository.deleteAll();
		profileRepository.deleteAll();

		alice = profileRepository.save(new Profile("sub-alice", "alice", "Alice"));
		bob = profileRepository.save(new Profile("sub-bob", "bob", "Bob Smith"));
		vera = profileRepository.save(new Profile("sub-vera", "vera", "Vera"));
		nora = profileRepository.save(new Profile("sub-nora", "nora", "Nora"));

		room = roomRepository.save(new Room("Biology Midterm"));
		roomMemberRepository.save(new RoomMember(room.getId(), alice.getId(), RoomRole.OWNER));
		roomMemberRepository.save(new RoomMember(room.getId(), bob.getId(), RoomRole.EDITOR));
		roomMemberRepository.save(new RoomMember(room.getId(), vera.getId(), RoomRole.VIEWER));
	}

	@Test
	void strokeDrawnInOneBrowserReachesTheOtherBrowser() throws Exception {
		String documentId = newDocumentId();
		TestBrowser aliceBrowser = connect(documentId, alice);
		JsonNode aliceWelcome = aliceBrowser.waitForMessage("welcome");
		String aliceUserId = aliceWelcome.get("you").get("userId").asString();

		TestBrowser bobBrowser = connect(documentId, bob);
		bobBrowser.waitForMessage("welcome");
		JsonNode joinedMessage = aliceBrowser.waitForMessage("participant_joined");
		assertThat(joinedMessage.get("participant").get("name").asString()).isEqualTo("Bob Smith");

		aliceBrowser.send(createStrokeMessage("op-1", "stroke-1"));

		JsonNode createdMessage = bobBrowser.waitForMessage("annotation_created");
		assertThat(createdMessage.get("opId").asString()).isEqualTo("op-1");
		assertThat(createdMessage.get("userId").asString()).isEqualTo(aliceUserId);
		assertThat(createdMessage.get("annotation").get("id").asString()).isEqualTo("stroke-1");

		// The sender already drew the stroke locally, so the server does not echo it back.
		assertThat(aliceBrowser.hasMessage("annotation_created")).isFalse();

		aliceBrowser.close();
		bobBrowser.close();
	}

	@Test
	void browserThatJoinsLaterReceivesExistingStrokes() throws Exception {
		String documentId = newDocumentId();
		TestBrowser aliceBrowser = connect(documentId, alice);
		aliceBrowser.waitForMessage("welcome");
		aliceBrowser.send(createStrokeMessage("op-1", "stroke-1"));
		aliceBrowser.send(createStrokeMessage("op-2", "stroke-2"));
		aliceBrowser.send("""
				{"type": "delete_annotation", "opId": "op-3", "annotationId": "stroke-1"}
				""");

		// Give the server a moment to handle the three messages before the next browser joins.
		Thread.sleep(300);

		TestBrowser veraBrowser = connect(documentId, vera);
		JsonNode veraWelcome = veraBrowser.waitForMessage("welcome");

		JsonNode annotations = veraWelcome.get("annotations");
		assertThat(annotations.size()).isEqualTo(1);
		assertThat(annotations.get(0).get("id").asString()).isEqualTo("stroke-2");
		assertThat(veraWelcome.get("participants").size()).isEqualTo(2);

		aliceBrowser.close();
		veraBrowser.close();
	}

	@Test
	void cursorMovesAreSentToOtherBrowsers() throws Exception {
		String documentId = newDocumentId();
		TestBrowser aliceBrowser = connect(documentId, alice);
		aliceBrowser.waitForMessage("welcome");
		TestBrowser bobBrowser = connect(documentId, bob);
		bobBrowser.waitForMessage("welcome");

		aliceBrowser.send("""
				{"type": "cursor_move", "page": 2, "x": 0.25, "y": 0.5}
				""");

		JsonNode cursorMessage = bobBrowser.waitForMessage("cursor_moved");
		assertThat(cursorMessage.get("page").asInt()).isEqualTo(2);
		assertThat(cursorMessage.get("x").asDouble()).isEqualTo(0.25);
		assertThat(cursorMessage.get("y").asDouble()).isEqualTo(0.5);

		aliceBrowser.close();
		bobBrowser.close();
	}

	@Test
	void browsersOnDifferentDocumentsDoNotSeeEachOther() throws Exception {
		TestBrowser aliceBrowser = connect(newDocumentId(), alice);
		aliceBrowser.waitForMessage("welcome");
		TestBrowser bobBrowser = connect(newDocumentId(), bob);
		bobBrowser.waitForMessage("welcome");

		aliceBrowser.send(createStrokeMessage("op-1", "stroke-1"));

		assertThat(bobBrowser.hasMessage("annotation_created")).isFalse();

		aliceBrowser.close();
		bobBrowser.close();
	}

	@Test
	void unknownMessageTypeIsAnsweredWithAnError() throws Exception {
		TestBrowser aliceBrowser = connect(newDocumentId(), alice);
		aliceBrowser.waitForMessage("welcome");

		aliceBrowser.send("""
				{"type": "launch_rocket"}
				""");

		JsonNode errorMessage = aliceBrowser.waitForMessage("error");
		assertThat(errorMessage.get("message").asString()).contains("launch_rocket");

		aliceBrowser.close();
	}

	// ---- Who may connect ----

	@Test
	void connectionWithoutATokenIsRejected() {
		URI uri = socketUri(room.getId().toString(), newDocumentId());

		assertThatThrownBy(() -> TestBrowser.connect(uri, List.of("studycollab")))
				.isInstanceOf(ExecutionException.class)
				.hasMessageContaining("401");
	}

	@Test
	void connectionWithAnInvalidTokenIsRejected() {
		URI uri = socketUri(room.getId().toString(), newDocumentId());

		assertThatThrownBy(() -> TestBrowser.connect(uri, List.of("studycollab", "bearer.forged-token")))
				.isInstanceOf(ExecutionException.class)
				.hasMessageContaining("401");
	}

	@Test
	void nonMemberIsDisconnectedWithoutSeeingAnything() throws Exception {
		TestBrowser noraBrowser = connect(newDocumentId(), nora);

		assertThat(noraBrowser.waitForClose().getCode()).isEqualTo(CloseStatus.POLICY_VIOLATION.getCode());
		assertThat(noraBrowser.hasMessage("welcome")).isFalse();
	}

	@Test
	void connectionWithoutARoomIsRejected() throws Exception {
		URI uri = socketUri("not-a-uuid", newDocumentId());
		TestBrowser aliceBrowser = TestBrowser.connect(uri, protocolsFor(alice));

		assertThat(aliceBrowser.waitForClose().getCode()).isEqualTo(CloseStatus.POLICY_VIOLATION.getCode());
	}

	@Test
	void documentIdFromAnotherRoomDoesNotGiveAccessToThatRoom() throws Exception {
		Room norasRoom = roomRepository.save(new Room("Nora's room"));
		roomMemberRepository.save(new RoomMember(norasRoom.getId(), nora.getId(), RoomRole.OWNER));
		String documentId = newDocumentId();

		TestBrowser aliceBrowser = connect(documentId, alice);
		aliceBrowser.waitForMessage("welcome");
		aliceBrowser.send(createStrokeMessage("op-1", "stroke-1"));

		// Nora names her own room, but the document ID that Alice is using.
		URI uri = socketUri(norasRoom.getId().toString(), documentId);
		TestBrowser noraBrowser = TestBrowser.connect(uri, protocolsFor(nora));
		JsonNode noraWelcome = noraBrowser.waitForMessage("welcome");
		assertThat(noraWelcome.get("participants").size()).isEqualTo(1);

		aliceBrowser.send(createStrokeMessage("op-2", "stroke-2"));
		assertThat(noraBrowser.hasMessage("annotation_created")).isFalse();

		aliceBrowser.close();
		noraBrowser.close();
	}

	// ---- Who may edit ----

	@Test
	void viewerCanWatchButNotEdit() throws Exception {
		String documentId = newDocumentId();
		TestBrowser aliceBrowser = connect(documentId, alice);
		aliceBrowser.waitForMessage("welcome");
		TestBrowser veraBrowser = connect(documentId, vera);
		assertThat(veraBrowser.waitForMessage("welcome").get("role").asString()).isEqualTo("VIEWER");

		aliceBrowser.send(createStrokeMessage("op-1", "stroke-1"));
		veraBrowser.waitForMessage("annotation_created");

		veraBrowser.send(createStrokeMessage("op-2", "stroke-2"));
		veraBrowser.waitForMessage("error");
		veraBrowser.send("""
				{"type": "update_annotation", "opId": "op-3", "annotationId": "stroke-1", "changes": {"color": "#dc2626"}}
				""");
		veraBrowser.waitForMessage("error");
		veraBrowser.send("""
				{"type": "delete_annotation", "opId": "op-4", "annotationId": "stroke-1"}
				""");
		veraBrowser.waitForMessage("error");

		// Bob joins last and must see Alice's stroke exactly as she drew it, and nothing from Vera.
		TestBrowser bobBrowser = connect(documentId, bob);
		JsonNode annotations = bobBrowser.waitForMessage("welcome").get("annotations");
		assertThat(annotations.size()).isEqualTo(1);
		assertThat(annotations.get(0).get("id").asString()).isEqualTo("stroke-1");
		assertThat(annotations.get(0).get("color").asString()).isEqualTo("#1f2937");

		aliceBrowser.close();
		veraBrowser.close();
		bobBrowser.close();
	}

	// ---- Membership changes while connected ----

	@Test
	void removingAMemberClosesTheirSocket() throws Exception {
		String documentId = newDocumentId();
		TestBrowser aliceBrowser = connect(documentId, alice);
		aliceBrowser.waitForMessage("welcome");
		TestBrowser bobBrowser = connect(documentId, bob);
		bobBrowser.waitForMessage("welcome");

		// Goes through the real Redis container, like a removal through the API would.
		roomService.removeMember(room.getId(), alice, bob.getId());

		assertThat(bobBrowser.waitForClose().getCode()).isEqualTo(CloseStatus.POLICY_VIOLATION.getCode());
		aliceBrowser.waitForMessage("participant_left");

		aliceBrowser.close();
	}

	@Test
	void editorMadeAViewerIsToldAndCanNoLongerEdit() throws Exception {
		TestBrowser bobBrowser = connect(newDocumentId(), bob);
		assertThat(bobBrowser.waitForMessage("welcome").get("role").asString()).isEqualTo("EDITOR");

		roomService.changeMemberRole(room.getId(), alice, bob.getId(), RoomRole.VIEWER);

		assertThat(bobBrowser.waitForMessage("role_changed").get("role").asString()).isEqualTo("VIEWER");
		bobBrowser.send(createStrokeMessage("op-1", "stroke-1"));
		bobBrowser.waitForMessage("error");

		bobBrowser.close();
	}

	@Test
	void removedMemberCannotEditEvenIfTheRedisMessageIsLost() throws Exception {
		TestBrowser bobBrowser = connect(newDocumentId(), bob);
		bobBrowser.waitForMessage("welcome");

		// Deleting the row directly skips RoomService, so nothing is sent through Redis.
		RoomMember membership = roomMemberRepository.findByRoomIdAndProfileId(room.getId(), bob.getId()).get();
		roomMemberRepository.delete(membership);
		bobBrowser.send(createStrokeMessage("op-1", "stroke-1"));

		assertThat(bobBrowser.waitForClose().getCode()).isEqualTo(CloseStatus.POLICY_VIOLATION.getCode());
	}

	// ---- Helpers ----

	/** Connects to the document in the test room, signed in as this person. */
	private TestBrowser connect(String documentId, Profile profile) throws Exception {
		URI uri = socketUri(room.getId().toString(), documentId);
		return TestBrowser.connect(uri, protocolsFor(profile));
	}

	private URI socketUri(String roomId, String documentId) {
		return URI.create("ws://localhost:" + port + "/ws?roomId=" + roomId + "&documentId=" + documentId);
	}

	/** The same two subprotocols the web app sends. */
	private static List<String> protocolsFor(Profile profile) {
		return List.of("studycollab", "bearer." + TEST_TOKEN_PREFIX + profile.getCognitoSub());
	}

	private static Jwt decodeTestToken(String token) {
		if (!token.startsWith(TEST_TOKEN_PREFIX)) {
			throw new BadJwtException("Not a test token");
		}
		String cognitoSub = token.substring(TEST_TOKEN_PREFIX.length());
		return Jwt.withTokenValue(token).header("alg", "none").subject(cognitoSub).build();
	}

	private static String newDocumentId() {
		// Each test uses its own document so annotations from one test never show up in another.
		return "test-document-" + UUID.randomUUID();
	}

	private static String createStrokeMessage(String opId, String annotationId) {
		return """
				{
				  "type": "create_annotation",
				  "opId": "%s",
				  "annotation": {
				    "id": "%s",
				    "kind": "stroke",
				    "page": 1,
				    "color": "#1f2937",
				    "size": 0.004,
				    "points": [[0.1, 0.1], [0.2, 0.2]]
				  }
				}
				""".formatted(opId, annotationId);
	}

	/** A WebSocket client that stores every message it receives so the test can check them. */
	private static class TestBrowser extends TextWebSocketHandler {

		private final BlockingQueue<JsonNode> receivedMessages = new LinkedBlockingQueue<>();
		private final CompletableFuture<CloseStatus> closeStatus = new CompletableFuture<>();
		private WebSocketSession session;

		static TestBrowser connect(URI uri, List<String> subprotocols) throws Exception {
			TestBrowser browser = new TestBrowser();

			// Real browsers always send an Origin header, and the server only accepts the Next.js origin.
			WebSocketHttpHeaders headers = new WebSocketHttpHeaders();
			headers.setOrigin("http://localhost:3000");
			headers.setSecWebSocketProtocol(subprotocols);

			StandardWebSocketClient client = new StandardWebSocketClient();
			browser.session = client.execute(browser, headers, uri).get(5, TimeUnit.SECONDS);
			return browser;
		}

		@Override
		protected void handleTextMessage(WebSocketSession session, TextMessage message) {
			JsonNode parsedMessage = JSON_MAPPER.readTree(message.getPayload());
			receivedMessages.add(parsedMessage);
		}

		@Override
		public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
			closeStatus.complete(status);
		}

		/** Waits up to 5 seconds for the server to close the connection. */
		CloseStatus waitForClose() throws Exception {
			return closeStatus.get(5, TimeUnit.SECONDS);
		}

		void send(String json) throws Exception {
			session.sendMessage(new TextMessage(json));
		}

		/** Waits up to 5 seconds for a message of the given type, skipping any other messages. */
		JsonNode waitForMessage(String messageType) throws InterruptedException {
			long deadline = System.currentTimeMillis() + 5_000;
			while (System.currentTimeMillis() < deadline) {
				JsonNode message = receivedMessages.poll(100, TimeUnit.MILLISECONDS);
				if (message != null && message.get("type").asString().equals(messageType)) {
					return message;
				}
			}
			throw new AssertionError("Did not receive a " + messageType + " message within 5 seconds");
		}

		/** Waits half a second and reports whether a message of the given type arrived. */
		boolean hasMessage(String messageType) throws InterruptedException {
			long deadline = System.currentTimeMillis() + 500;
			while (System.currentTimeMillis() < deadline) {
				JsonNode message = receivedMessages.poll(50, TimeUnit.MILLISECONDS);
				if (message != null && message.get("type").asString().equals(messageType)) {
					return true;
				}
			}
			return false;
		}

		void close() throws Exception {
			session.close();
		}

	}

}
