package com.studycollab.realtime;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.web.socket.WebSocketSession;

import tools.jackson.databind.node.ObjectNode;

/**
 * Everything the realtime server keeps in memory for one document:
 * who is connected, and the annotations drawn so far.
 *
 * This is a  prototype. Nothing here is saved, so a server restart clears every annotation.
 * Later stages moves annotations into Postgres.
 *
 * Several WebSocket connections can call these methods at the same time, so every method is
 * synchronized. AnnotationSocketHandler also holds this channel's lock while it handles each event,
 * so events for one document happen one at a time. The methods return copies of the lists so
 * callers can loop over them safely.
 */
public class DocumentChannel {

	/** Cursor colours handed out in order as people join. */
	private static final String[] CURSOR_COLORS = {
			"#e11d48", "#2563eb", "#16a34a", "#d97706", "#9333ea", "#0891b2", "#db2777", "#65a30d"
	};

	/** Open connections (wrapped so they are safe to send to from several threads), keyed by WebSocket session ID. */
	private final Map<String, WebSocketSession> sessionsById = new LinkedHashMap<>();

	/** The person behind each connection, keyed by WebSocket session ID. */
	private final Map<String, Participant> participantsBySessionId = new LinkedHashMap<>();

	/** Annotations in the order they were drawn, keyed by annotation ID. */
	private final Map<String, ObjectNode> annotationsById = new LinkedHashMap<>();

	/** How many people have ever joined. Used to pick the next cursor colour. */
	private int joinCount = 0;

	public synchronized String pickNextCursorColor() {
		String color = CURSOR_COLORS[joinCount % CURSOR_COLORS.length];
		joinCount = joinCount + 1;
		return color;
	}

	public synchronized void addConnection(WebSocketSession session, Participant participant) {
		sessionsById.put(session.getId(), session);
		participantsBySessionId.put(session.getId(), participant);
	}

	/** Removes a connection and returns the person who left, or null if the session was unknown. */
	public synchronized Participant removeConnection(WebSocketSession session) {
		sessionsById.remove(session.getId());
		return participantsBySessionId.remove(session.getId());
	}

	public synchronized boolean isEmpty() {
		return sessionsById.isEmpty();
	}

	/** The thread-safe session stored for this connection, or null if the connection is unknown. */
	public synchronized WebSocketSession getSafeSession(WebSocketSession session) {
		return sessionsById.get(session.getId());
	}

	public synchronized Participant getParticipant(WebSocketSession session) {
		return participantsBySessionId.get(session.getId());
	}

	public synchronized List<Participant> getParticipants() {
		return new ArrayList<>(participantsBySessionId.values());
	}

	/** Every open connection. */
	public synchronized List<WebSocketSession> getSessions() {
		return new ArrayList<>(sessionsById.values());
	}

	/** Every open connection except the given one. */
	public synchronized List<WebSocketSession> getSessionsExcept(WebSocketSession excludedSession) {
		List<WebSocketSession> otherSessions = new ArrayList<>();
		for (WebSocketSession session : sessionsById.values()) {
			if (!session.getId().equals(excludedSession.getId())) {
				otherSessions.add(session);
			}
		}
		return otherSessions;
	}

	public synchronized List<ObjectNode> getAnnotations() {
		List<ObjectNode> copies = new ArrayList<>();
		for (ObjectNode annotation : annotationsById.values()) {
			copies.add(annotation.deepCopy());
		}
		return copies;
	}

	public synchronized void createAnnotation(String annotationId, ObjectNode annotation) {
		annotationsById.put(annotationId, annotation.deepCopy());
	}

	/** Copies the changed fields onto the stored annotation. Does nothing if the annotation does not exist. */
	public synchronized void updateAnnotation(String annotationId, ObjectNode changes) {
		ObjectNode existingAnnotation = annotationsById.get(annotationId);
		if (existingAnnotation == null) {
			return;
		}
		existingAnnotation.setAll(changes.deepCopy());
	}

	public synchronized void deleteAnnotation(String annotationId) {
		annotationsById.remove(annotationId);
	}

}
