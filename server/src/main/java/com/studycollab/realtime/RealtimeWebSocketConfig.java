package com.studycollab.realtime;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.standard.ServletServerContainerFactoryBean;
import org.springframework.web.socket.server.support.DefaultHandshakeHandler;

/**
 * Turns on the WebSocket endpoint, but only when the app runs with the "realtime" profile.
 * The API and worker profiles never open a WebSocket.
 *
 * Browsers connect to: ws://host:8081/ws?roomId=...&documentId=...
 * and send their access token as described in {@link WebSocketTokenResolver}.
 */
@Configuration
@EnableWebSocket
@Profile("realtime")
public class RealtimeWebSocketConfig implements WebSocketConfigurer {

	/** The largest message we accept. A long pen stroke with many points is the biggest message we expect. */
	private static final int MAX_MESSAGE_SIZE_BYTES = 256 * 1024;

	private final AnnotationSocketHandler annotationSocketHandler;
	private final String[] allowedOrigins;

	public RealtimeWebSocketConfig(
			AnnotationSocketHandler annotationSocketHandler,
			@Value("${app.realtime.allowed-origins}") String[] allowedOrigins) {
		this.annotationSocketHandler = annotationSocketHandler;
		this.allowedOrigins = allowedOrigins;
	}

	@Override
	public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
		DefaultHandshakeHandler handshakeHandler = new DefaultHandshakeHandler();
		handshakeHandler.setSupportedProtocols(WebSocketTokenResolver.SUBPROTOCOL);

		// Only pages served from these origins (the Next.js app) may open a socket.
		registry.addHandler(annotationSocketHandler, "/ws")
				.setHandshakeHandler(handshakeHandler)
				.setAllowedOrigins(allowedOrigins);
	}

	/** Raises the default 8 KB message size limit so long strokes fit in one message. */
	@Bean
	public ServletServerContainerFactoryBean webSocketContainer() {
		ServletServerContainerFactoryBean container = new ServletServerContainerFactoryBean();
		container.setMaxTextMessageBufferSize(MAX_MESSAGE_SIZE_BYTES);
		return container;
	}

}
