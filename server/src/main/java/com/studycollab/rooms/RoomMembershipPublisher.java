package com.studycollab.rooms;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import tools.jackson.databind.json.JsonMapper;

/**
 * Tells the realtime service about membership changes, through Redis.
 *
 * The API and the realtime service are separate processes, so the API can't close a WebSocket itself.
 */
@Component
public class RoomMembershipPublisher {

	/** The Redis pub/sub channel. The realtime service subscribes to it. */
	public static final String REDIS_CHANNEL = "room-membership-changed";

	private static final Logger log = LoggerFactory.getLogger(RoomMembershipPublisher.class);

	private final StringRedisTemplate redisTemplate;
	private final JsonMapper jsonMapper;

	public RoomMembershipPublisher(StringRedisTemplate redisTemplate, JsonMapper jsonMapper) {
		this.redisTemplate = redisTemplate;
		this.jsonMapper = jsonMapper;
	}

	/**
	 * Runs only after the database change is committed. If we published earlier, the realtime
	 * service could read the database too soon and still see the old membership.
	 */
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void publish(RoomMembershipChangedEvent event) {
		try {
			String json = jsonMapper.writeValueAsString(event);
			redisTemplate.convertAndSend(REDIS_CHANNEL, json);
		} catch (RuntimeException exception) {
			// The change itself is saved, so the request must not fail. The person can't edit any more,
			// because every edit checks the database, but an open socket stays open until it reconnects.
			log.error("Could not announce a membership change in room {}", event.roomId(), exception);
		}
	}

}
