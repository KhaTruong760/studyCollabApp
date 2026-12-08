package com.studycollab.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import com.studycollab.TestcontainersConfiguration;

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

	@LocalServerPort
	private int port;

	@Test
	void strokeDrawnInOneBrowserReachesTheOtherBrowser() throws Exception {
		String documentId = newDocumentId();
		TestBrowser alice = TestBrowser.connect(port, documentId, "Alice");
		JsonNode aliceWelcome = alice.waitForMessage("welcome");
		String aliceUserId = aliceWelcome.get("you").get("userId").asString();

		// Browsers encode a space in the URL as "+", so this is how "Bob Smith" arrives.
		TestBrowser bob = TestBrowser.connect(port, documentId, "Bob+Smith");
		bob.waitForMessage("welcome");
		JsonNode joinedMessage = alice.waitForMessage("participant_joined");
		assertThat(joinedMessage.get("participant").get("name").asString()).isEqualTo("Bob Smith");

		alice.send(createStrokeMessage("op-1", "stroke-1"));

		JsonNode createdMessage = bob.waitForMessage("annotation_created");
		assertThat(createdMessage.get("opId").asString()).isEqualTo("op-1");
		assertThat(createdMessage.get("userId").asString()).isEqualTo(aliceUserId);
		assertThat(createdMessage.get("annotation").get("id").asString()).isEqualTo("stroke-1");

		// The sender already drew the stroke locally, so the server does not echo it back.
		assertThat(alice.hasMessage("annotation_created")).isFalse();

		alice.close();
		bob.close();
	}

	@Test
	void browserThatJoinsLaterReceivesExistingStrokes() throws Exception {
		String documentId = newDocumentId();
		TestBrowser alice = TestBrowser.connect(port, documentId, "Alice");
		alice.waitForMessage("welcome");
		alice.send(createStrokeMessage("op-1", "stroke-1"));
		alice.send(createStrokeMessage("op-2", "stroke-2"));
		alice.send("""
				{"type": "delete_annotation", "opId": "op-3", "annotationId": "stroke-1"}
				""");

		// Give the server a moment to handle the three messages before the next browser joins.
		Thread.sleep(300);

		TestBrowser carol = TestBrowser.connect(port, documentId, "Carol");
		JsonNode carolWelcome = carol.waitForMessage("welcome");

		JsonNode annotations = carolWelcome.get("annotations");
		assertThat(annotations.size()).isEqualTo(1);
		assertThat(annotations.get(0).get("id").asString()).isEqualTo("stroke-2");
		assertThat(carolWelcome.get("participants").size()).isEqualTo(2);

		alice.close();
		carol.close();
	}

	@Test
	void cursorMovesAreSentToOtherBrowsers() throws Exception {
		String documentId = newDocumentId();
		TestBrowser alice = TestBrowser.connect(port, documentId, "Alice");
		alice.waitForMessage("welcome");
		TestBrowser bob = TestBrowser.connect(port, documentId, "Bob");
		bob.waitForMessage("welcome");

		alice.send("""
				{"type": "cursor_move", "page": 2, "x": 0.25, "y": 0.5}
				""");

		JsonNode cursorMessage = bob.waitForMessage("cursor_moved");
		assertThat(cursorMessage.get("page").asInt()).isEqualTo(2);
		assertThat(cursorMessage.get("x").asDouble()).isEqualTo(0.25);
		assertThat(cursorMessage.get("y").asDouble()).isEqualTo(0.5);

		alice.close();
		bob.close();
	}

	@Test
	void browsersOnDifferentDocumentsDoNotSeeEachOther() throws Exception {
		TestBrowser alice = TestBrowser.connect(port, newDocumentId(), "Alice");
		alice.waitForMessage("welcome");
		TestBrowser bob = TestBrowser.connect(port, newDocumentId(), "Bob");
		bob.waitForMessage("welcome");

		alice.send(createStrokeMessage("op-1", "stroke-1"));

		assertThat(bob.hasMessage("annotation_created")).isFalse();

		alice.close();
		bob.close();
	}

	@Test
	void unknownMessageTypeIsAnsweredWithAnError() throws Exception {
		TestBrowser alice = TestBrowser.connect(port, newDocumentId(), "Alice");
		alice.waitForMessage("welcome");

		alice.send("""
				{"type": "launch_rocket"}
				""");

		JsonNode errorMessage = alice.waitForMessage("error");
		assertThat(errorMessage.get("message").asString()).contains("launch_rocket");

		alice.close();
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
		private WebSocketSession session;

		static TestBrowser connect(int port, String documentId, String name) throws Exception {
			TestBrowser browser = new TestBrowser();
			URI uri = URI.create("ws://localhost:" + port + "/ws?documentId=" + documentId + "&name=" + name);

			// Real browsers always send an Origin header, and the server only accepts the Next.js origin.
			WebSocketHttpHeaders headers = new WebSocketHttpHeaders();
			headers.setOrigin("http://localhost:3000");

			StandardWebSocketClient client = new StandardWebSocketClient();
			browser.session = client.execute(browser, headers, uri).get(5, TimeUnit.SECONDS);
			return browser;
		}

		@Override
		protected void handleTextMessage(WebSocketSession session, TextMessage message) {
			JsonNode parsedMessage = JSON_MAPPER.readTree(message.getPayload());
			receivedMessages.add(parsedMessage);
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
