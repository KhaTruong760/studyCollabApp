package com.studycollab.realtime;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

import com.studycollab.rooms.RoomMembershipPublisher;

/** Subscribes the realtime service to the Redis channels it needs. */
@Configuration
@Profile("realtime")
public class RealtimeRedisConfig {

	@Bean
	public RedisMessageListenerContainer redisMessageListenerContainer(
			RedisConnectionFactory connectionFactory,
			RoomMembershipListener roomMembershipListener) {
		RedisMessageListenerContainer container = new RedisMessageListenerContainer();
		container.setConnectionFactory(connectionFactory);
		container.addMessageListener(roomMembershipListener, new ChannelTopic(RoomMembershipPublisher.REDIS_CHANNEL));
		return container;
	}

}
