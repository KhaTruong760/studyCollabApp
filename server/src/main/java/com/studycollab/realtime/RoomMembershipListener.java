package com.studycollab.realtime;

import java.nio.charset.StandardCharsets;

import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.stereotype.Component;

import com.studycollab.rooms.RoomMembershipChangedEvent;

import tools.jackson.databind.json.JsonMapper;

/** Receives the membership changes that RoomMembershipPublisher sends through Redis. */
@Component
@Profile("realtime")
public class RoomMembershipListener implements MessageListener {

	private final AnnotationSocketHandler annotationSocketHandler;
	private final JsonMapper jsonMapper;

	public RoomMembershipListener(AnnotationSocketHandler annotationSocketHandler, JsonMapper jsonMapper) {
		this.annotationSocketHandler = annotationSocketHandler;
		this.jsonMapper = jsonMapper;
	}

	@Override
	public void onMessage(Message message, byte[] pattern) {
		String json = new String(message.getBody(), StandardCharsets.UTF_8);
		RoomMembershipChangedEvent event = jsonMapper.readValue(json, RoomMembershipChangedEvent.class);
		annotationSocketHandler.handleMembershipChanged(event.roomId(), event.profileId());
	}

}
