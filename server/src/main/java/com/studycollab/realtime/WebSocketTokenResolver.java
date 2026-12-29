package com.studycollab.realtime;

import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Finds the access token in a WebSocket handshake.
 *
 * Browsers can't set an Authorization header when they open a WebSocket. The one header they can
 * influence is the list of "subprotocols", so the web app sends two of them:
 *
 *   Sec-WebSocket-Protocol: studycollab, bearer.THE_ACCESS_TOKEN
 *
 * "studycollab" is the real protocol, which the server answers with. The second one only carries the token.
 * We don't put the token in the URL, because URLs end up in server logs.
 */
public class WebSocketTokenResolver implements BearerTokenResolver {

	/** The subprotocol both sides agree on. Must match web/src/lib/realtime/socket.ts. */
	public static final String SUBPROTOCOL = "studycollab";

	private static final String TOKEN_PREFIX = "bearer.";

	/** Returns the token, or null if there is none. Spring Security then answers 401. */
	@Override
	public String resolve(HttpServletRequest request) {
		String header = request.getHeader("Sec-WebSocket-Protocol");
		if (header == null) {
			return null;
		}

		for (String subprotocol : header.split(",")) {
			String trimmedSubprotocol = subprotocol.strip();
			if (trimmedSubprotocol.startsWith(TOKEN_PREFIX)) {
				return trimmedSubprotocol.substring(TOKEN_PREFIX.length());
			}
		}
		return null;
	}

}
