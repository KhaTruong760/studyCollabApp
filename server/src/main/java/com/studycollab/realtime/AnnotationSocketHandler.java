package com.studycollab.realtime;

import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;

import com.studycollab.common.web.ApiException;
import com.studycollab.identity.CurrentProfileLookup;
import com.studycollab.identity.Profile;
import com.studycollab.rooms.RoomAccessChecker;
import com.studycollab.rooms.RoomRole;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Prototype of the realtime service.
 *
 * Every browser viewing a document opens one WebSocket to this handler. When one browser draws,
 * moves its cursor, or edits an annotation, the handler passes the message on to every other
 * browser viewing the same document.
 *
 * Access rules:
 * - The handshake needs a valid access token (see RealtimeSecurityConfig).
 * - Only members of the room can connect.
 * - Every edit checks that the sender is still an editor or the owner. Viewers can only watch.
 * - When someone is removed from the room, their sockets are closed.
 */

@Component
// Written out in full because our Profile entity has the same name as Spring's @Profile annotation.
@org.springframework.context.annotation.Profile("realtime")
public class AnnotationSocketHandler extends TextWebSocketHandler {

	private static final Logger log = LoggerFactory.getLogger(AnnotationSocketHandler.class);

	/** Key used to remember, on each session, which document it belongs to. */
	private static final String CHANNEL_KEY_ATTRIBUTE = "channelKey";

	/** Key used to remember, on each session, whose connection it is. */
	private static final String PROFILE_ID_ATTRIBUTE = "profileId";

	/** The web app recognises the code of this status (1008) and shows "no access" instead of "offline". */
	private static final CloseStatus NOT_A_MEMBER = CloseStatus.POLICY_VIOLATION.withReason("You are not a member of this room");

	/** A slow client may take this long to receive one message before we disconnect it. */
	private static final int SEND_TIME_LIMIT_MILLISECONDS = 5_000;

	/** A slow client may have this many bytes waiting to be sent before we disconnect it. */
	private static final int SEND_BUFFER_LIMIT_BYTES = 512 * 1024;

	private final JsonMapper jsonMapper;
	private final CurrentProfileLookup currentProfileLookup;
	private final RoomAccessChecker roomAccessChecker;

	/**
	 * One channel per document, created when the first person opens it.
	 * Channels are never removed, so annotations stay in memory after everyone leaves.
	 */
	private final Map<ChannelKey, DocumentChannel> channelsByKey = new ConcurrentHashMap<>();

	public AnnotationSocketHandler(
			JsonMapper jsonMapper,
			CurrentProfileLookup currentProfileLookup,
			RoomAccessChecker roomAccessChecker) {
		this.jsonMapper = jsonMapper;
		this.currentProfileLookup = currentProfileLookup;
		this.roomAccessChecker = roomAccessChecker;
	}

	/**
	 * Identifies one document in one room. The room is part of the key because membership is checked per room:
	 * naming a room you belong to must not give access to a document in another room.
	 */
	private record ChannelKey(UUID roomId, String documentId) {
	}

	// ---- Connection lifecycle ----

	@Override
	public void afterConnectionEstablished(WebSocketSession session) throws IOException {
		UUID roomId = readRoomId(session);
		String documentId = readQueryParameter(session, "documentId");
		if (roomId == null || documentId == null || documentId.isBlank()) {
			session.close(CloseStatus.POLICY_VIOLATION.withReason("roomId and documentId are required"));
			return;
		}

		Profile profile;
		try {
			profile = currentProfileLookup.requireProfile(readAccessToken(session));
		} catch (ApiException exception) {
			session.close(CloseStatus.POLICY_VIOLATION.withReason("Create your profile first"));
			return;
		}

		// Checked before anything is created, so strangers can't fill our memory with empty channels.
		if (roomAccessChecker.findRole(roomId, profile.getId()).isEmpty()) {
			session.close(NOT_A_MEMBER);
			return;
		}

		// Two threads may broadcast to the same browser at the same moment, but a plain
		// WebSocketSession does not allow concurrent sends. The decorator queues them up safely.
		WebSocketSession safeSession = new ConcurrentWebSocketSessionDecorator(
				session, SEND_TIME_LIMIT_MILLISECONDS, SEND_BUFFER_LIMIT_BYTES);
		ChannelKey channelKey = new ChannelKey(roomId, documentId);
		safeSession.getAttributes().put(CHANNEL_KEY_ATTRIBUTE, channelKey);
		safeSession.getAttributes().put(PROFILE_ID_ATTRIBUTE, profile.getId());

		DocumentChannel channel = channelsByKey.computeIfAbsent(channelKey, key -> new DocumentChannel());

		boolean wasRemovedWhileJoining = false;
		// See handleTextMessage for why we hold the channel's lock here.
		synchronized (channel) {
			String userId = UUID.randomUUID().toString();
			Participant participant = new Participant(userId, profile.getDisplayName(), channel.pickNextCursorColor());
			channel.addConnection(safeSession, participant);

			// Read the role again now that this connection is in the channel. If the person was removed
			// before this point, we see it here. If they are removed after it, handleMembershipChanged
			// finds this connection and closes it. Either way, nobody slips through.
			Optional<RoomRole> role = roomAccessChecker.findRole(roomId, profile.getId());
			if (role.isEmpty()) {
				channel.removeConnection(safeSession);
				wasRemovedWhileJoining = true;
			} else {
				announceNewParticipant(channel, safeSession, participant, role.get());
			}
		}

		if (wasRemovedWhileJoining) {
			safeSession.close(NOT_A_MEMBER);
			return;
		}
		log.info("{} joined document {} in room {}", profile.getHandle(), documentId, roomId);
	}

	private void announceNewParticipant(DocumentChannel channel, WebSocketSession session, Participant participant, RoomRole role) {
		// Tell everyone else that someone joined.
		ObjectNode joinedMessage = jsonMapper.createObjectNode();
		joinedMessage.put("type", "participant_joined");
		joinedMessage.set("participant", jsonMapper.valueToTree(participant));
		sendToOthers(channel, session, joinedMessage);

		// Tell the new browser who it is, what it may do, who else is here, and what has been drawn so far.
		//
		// This must come AFTER "participant_joined". If the new browser has already hung up,
		// this send fails and the server calls afterConnectionClosed straight away, on this same
		// thread, which tells everyone "participant_left". Sending "joined" first guarantees
		// the others see "joined" before "left", and do not keep showing someone who is gone.
		ObjectNode welcomeMessage = jsonMapper.createObjectNode();
		welcomeMessage.put("type", "welcome");
		welcomeMessage.set("you", jsonMapper.valueToTree(participant));
		welcomeMessage.put("role", role.name());
		welcomeMessage.set("participants", jsonMapper.valueToTree(channel.getParticipants()));
		ArrayNode annotationList = welcomeMessage.putArray("annotations");
		for (ObjectNode annotation : channel.getAnnotations()) {
			annotationList.add(annotation);
		}
		sendMessage(session, welcomeMessage);
	}

	@Override
	public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
		DocumentChannel channel = findChannel(session);
		if (channel == null) {
			return;
		}

		Participant participant;
		// See handleTextMessage for why we hold the channel's lock here.
		synchronized (channel) {
			participant = channel.removeConnection(session);
			if (participant == null) {
				return;
			}

			ObjectNode leftMessage = jsonMapper.createObjectNode();
			leftMessage.put("type", "participant_left");
			leftMessage.put("userId", participant.userId());
			sendToOthers(channel, session, leftMessage);
		}

		log.info("{} left {}", participant.name(), session.getAttributes().get(CHANNEL_KEY_ATTRIBUTE));
	}

	// ---- Membership changes ----

	/**
	 * Called when someone was removed from a room, left it, or got a different role. Closes their
	 * sockets if they are no longer a member, and otherwise tells their browser the current role.
	 *
	 * Synchronized so two quick changes are handled one after the other, and the last role sent is the newest.
	 */
	public synchronized void handleMembershipChanged(UUID roomId, UUID profileId) {
		List<WebSocketSession> theirSessions = findSessions(roomId, profileId);
		if (theirSessions.isEmpty()) {
			return;
		}

		Optional<RoomRole> role = roomAccessChecker.findRole(roomId, profileId);
		for (WebSocketSession session : theirSessions) {
			if (role.isEmpty()) {
				closeSession(session, NOT_A_MEMBER);
			} else {
				ObjectNode roleChangedMessage = jsonMapper.createObjectNode();
				roleChangedMessage.put("type", "role_changed");
				roleChangedMessage.put("role", role.get().name());
				sendMessage(session, roleChangedMessage);
			}
		}
	}

	/** Every connection this person has to any document in the room. */
	private List<WebSocketSession> findSessions(UUID roomId, UUID profileId) {
		List<WebSocketSession> theirSessions = new ArrayList<>();
		for (Map.Entry<ChannelKey, DocumentChannel> entry : channelsByKey.entrySet()) {
			if (!entry.getKey().roomId().equals(roomId)) {
				continue;
			}
			for (WebSocketSession session : entry.getValue().getSessions()) {
				if (profileId.equals(session.getAttributes().get(PROFILE_ID_ATTRIBUTE))) {
					theirSessions.add(session);
				}
			}
		}
		return theirSessions;
	}

	// ---- Incoming messages ----

	@Override
	protected void handleTextMessage(WebSocketSession rawSession, TextMessage message) {
		DocumentChannel channel = findChannel(rawSession);
		if (channel == null) {
			return;
		}
		Participant sender = channel.getParticipant(rawSession);
		WebSocketSession session = channel.getSafeSession(rawSession);
		if (sender == null || session == null) {
			return;
		}

		JsonNode parsedMessage;
		try {
			parsedMessage = jsonMapper.readTree(message.getPayload());
		} catch (JacksonException exception) {
			sendError(session, "Message is not valid JSON");
			return;
		}
		if (!parsedMessage.isObject()) {
			sendError(session, "Message must be a JSON object");
			return;
		}

		ObjectNode incoming = (ObjectNode) parsedMessage;
		String messageType = readString(incoming, "type");
		if (messageType == null) {
			sendError(session, "Message has no type");
			return;
		}

		if (isEdit(messageType) && !checkMayEdit(session)) {
			return;
		}

		// Events for one document (joins, leaves and messages) are handled one at a time while
		// holding the channel's lock. That way every browser receives them in the same order.
		// Without it, a "participant_left" could overtake a newcomer's "welcome" message, and the
		// newcomer would keep showing a person who has already gone.
		synchronized (channel) {
			switch (messageType) {
				case "cursor_move" -> handleCursorMove(channel, session, sender, incoming);
				case "cursor_leave" -> handleCursorLeave(channel, session, sender);
				case "create_annotation" -> handleCreateAnnotation(channel, session, sender, incoming);
				case "update_annotation" -> handleUpdateAnnotation(channel, session, sender, incoming);
				case "delete_annotation" -> handleDeleteAnnotation(channel, session, sender, incoming);
				default -> sendError(session, "Unknown message type: " + messageType);
			}
		}
	}

	private static boolean isEdit(String messageType) {
		return messageType.equals("create_annotation")
				|| messageType.equals("update_annotation")
				|| messageType.equals("delete_annotation");
	}

	/**
	 * Reads the sender's role from the database, so a change of role counts from the very next edit.
	 * Returns false, after telling the sender why, if they may not edit.
	 *
	 * Cursor messages skip this check: every member may send them, and they arrive up to 20 times a second.
	 */
	private boolean checkMayEdit(WebSocketSession session) {
		ChannelKey channelKey = (ChannelKey) session.getAttributes().get(CHANNEL_KEY_ATTRIBUTE);
		UUID profileId = (UUID) session.getAttributes().get(PROFILE_ID_ATTRIBUTE);
		try {
			roomAccessChecker.requireRole(channelKey.roomId(), profileId, RoomRole.EDITOR);
			return true;
		} catch (ApiException exception) {
			if (exception.getStatus() == HttpStatus.NOT_FOUND) {
				// No longer a member at all.
				closeSession(session, NOT_A_MEMBER);
			} else {
				sendError(session, exception.getMessage());
			}
			return false;
		}
	}

	private void handleCursorMove(DocumentChannel channel, WebSocketSession session, Participant sender, ObjectNode incoming) {
		boolean hasPosition = isNumber(incoming, "page") && isNumber(incoming, "x") && isNumber(incoming, "y");
		if (!hasPosition) {
			sendError(session, "cursor_move needs page, x and y");
			return;
		}

		ObjectNode outgoing = jsonMapper.createObjectNode();
		outgoing.put("type", "cursor_moved");
		outgoing.put("userId", sender.userId());
		outgoing.put("page", incoming.get("page").asInt());
		outgoing.put("x", incoming.get("x").asDouble());
		outgoing.put("y", incoming.get("y").asDouble());
		sendToOthers(channel, session, outgoing);
	}

	private void handleCursorLeave(DocumentChannel channel, WebSocketSession session, Participant sender) {
		ObjectNode outgoing = jsonMapper.createObjectNode();
		outgoing.put("type", "cursor_left");
		outgoing.put("userId", sender.userId());
		sendToOthers(channel, session, outgoing);
	}

	private void handleCreateAnnotation(DocumentChannel channel, WebSocketSession session, Participant sender, ObjectNode incoming) {
		String opId = readString(incoming, "opId");
		JsonNode annotation = incoming.get("annotation");
		boolean annotationIsObject = annotation != null && annotation.isObject();
		if (opId == null || !annotationIsObject) {
			sendError(session, "create_annotation needs opId and annotation");
			return;
		}

		String annotationId = readString((ObjectNode) annotation, "id");
		if (annotationId == null) {
			sendError(session, "create_annotation needs annotation.id");
			return;
		}

		channel.createAnnotation(annotationId, (ObjectNode) annotation);

		ObjectNode outgoing = jsonMapper.createObjectNode();
		outgoing.put("type", "annotation_created");
		outgoing.put("opId", opId);
		outgoing.put("userId", sender.userId());
		outgoing.set("annotation", annotation);
		sendToOthers(channel, session, outgoing);
	}

	private void handleUpdateAnnotation(DocumentChannel channel, WebSocketSession session, Participant sender, ObjectNode incoming) {
		String opId = readString(incoming, "opId");
		String annotationId = readString(incoming, "annotationId");
		JsonNode changes = incoming.get("changes");
		boolean changesIsObject = changes != null && changes.isObject();
		if (opId == null || annotationId == null || !changesIsObject) {
			sendError(session, "update_annotation needs opId, annotationId and changes");
			return;
		}

		// An update may not change which annotation it is.
		ObjectNode safeChanges = (ObjectNode) changes;
		safeChanges.remove("id");

		channel.updateAnnotation(annotationId, safeChanges);

		ObjectNode outgoing = jsonMapper.createObjectNode();
		outgoing.put("type", "annotation_updated");
		outgoing.put("opId", opId);
		outgoing.put("userId", sender.userId());
		outgoing.put("annotationId", annotationId);
		outgoing.set("changes", safeChanges);
		sendToOthers(channel, session, outgoing);
	}

	private void handleDeleteAnnotation(DocumentChannel channel, WebSocketSession session, Participant sender, ObjectNode incoming) {
		String opId = readString(incoming, "opId");
		String annotationId = readString(incoming, "annotationId");
		if (opId == null || annotationId == null) {
			sendError(session, "delete_annotation needs opId and annotationId");
			return;
		}

		channel.deleteAnnotation(annotationId);

		ObjectNode outgoing = jsonMapper.createObjectNode();
		outgoing.put("type", "annotation_deleted");
		outgoing.put("opId", opId);
		outgoing.put("userId", sender.userId());
		outgoing.put("annotationId", annotationId);
		sendToOthers(channel, session, outgoing);
	}

	// ---- Sending ----

	private void sendToOthers(DocumentChannel channel, WebSocketSession sender, ObjectNode message) {
		List<WebSocketSession> otherSessions = channel.getSessionsExcept(sender);
		for (WebSocketSession otherSession : otherSessions) {
			sendMessage(otherSession, message);
		}
	}

	private void sendError(WebSocketSession session, String errorText) {
		ObjectNode errorMessage = jsonMapper.createObjectNode();
		errorMessage.put("type", "error");
		errorMessage.put("message", errorText);
		sendMessage(session, errorMessage);
	}

	private void sendMessage(WebSocketSession session, ObjectNode message) {
		if (!session.isOpen()) {
			return;
		}
		try {
			String json = jsonMapper.writeValueAsString(message);
			session.sendMessage(new TextMessage(json));
		} catch (IOException exception) {
			// The browser has gone away. afterConnectionClosed will clean up.
			log.debug("Could not send to session {}", session.getId(), exception);
		}
	}

	private void closeSession(WebSocketSession session, CloseStatus status) {
		try {
			session.close(status);
		} catch (IOException exception) {
			// The browser has gone away. afterConnectionClosed will clean up.
			log.debug("Could not close session {}", session.getId(), exception);
		}
	}

	// ---- Small helpers ----

	private DocumentChannel findChannel(WebSocketSession session) {
		ChannelKey channelKey = (ChannelKey) session.getAttributes().get(CHANNEL_KEY_ATTRIBUTE);
		if (channelKey == null) {
			return null;
		}
		return channelsByKey.get(channelKey);
	}

	/** Reads one value from the connection URL, such as "abc" from ws://host/ws?documentId=abc. */
	private String readQueryParameter(WebSocketSession session, String parameterName) {
		URI uri = session.getUri();
		if (uri == null) {
			return null;
		}
		String encodedValue = UriComponentsBuilder.fromUri(uri).build().getQueryParams().getFirst(parameterName);
		if (encodedValue == null) {
			return null;
		}
		// URLDecoder turns "%20" and "+" back into spaces, matching how browsers encode query strings.
		return URLDecoder.decode(encodedValue, StandardCharsets.UTF_8);
	}

	/** Returns the room ID from the connection URL, or null if it is missing or not a UUID. */
	private UUID readRoomId(WebSocketSession session) {
		String roomIdText = readQueryParameter(session, "roomId");
		if (roomIdText == null) {
			return null;
		}
		try {
			return UUID.fromString(roomIdText);
		} catch (IllegalArgumentException exception) {
			return null;
		}
	}

	/** The token that Spring Security already checked during the handshake (see RealtimeSecurityConfig). */
	private Jwt readAccessToken(WebSocketSession session) {
		JwtAuthenticationToken authentication = (JwtAuthenticationToken) session.getPrincipal();
		return authentication.getToken();
	}

	/** Returns the text value of a field, or null if the field is missing, empty or not text. */
	private String readString(ObjectNode node, String fieldName) {
		JsonNode field = node.get(fieldName);
		if (field == null || !field.isString()) {
			return null;
		}
		String value = field.asString();
		if (value.isBlank()) {
			return null;
		}
		return value;
	}

	private boolean isNumber(ObjectNode node, String fieldName) {
		JsonNode field = node.get(fieldName);
		return field != null && field.isNumber();
	}

}
