import {
  clientMessageSchema,
  serverMessageSchema,
  type ClientMessage,
  type ServerMessage,
} from "@/lib/realtime/messages";

// Opens one WebSocket to the realtime server for one document.
//
// Week 2 keeps this simple: if the connection drops, it stays dropped until the page
// is reloaded. Week 5 adds automatic reconnecting and catching up on missed changes.

const DEFAULT_REALTIME_URL = "ws://localhost:8081/ws";

export type ConnectionStatus = "connecting" | "connected" | "disconnected";

type OpenDocumentSocketOptions = {
  documentId: string;
  displayName: string;
  onMessage: (message: ServerMessage) => void;
  onStatusChange: (status: ConnectionStatus) => void;
};

export type DocumentSocket = {
  send: (message: ClientMessage) => void;
  close: () => void;
};

export function buildRealtimeUrl(documentId: string, displayName: string): string {
  const baseUrl = process.env.NEXT_PUBLIC_REALTIME_URL ?? DEFAULT_REALTIME_URL;
  const queryParameters = new URLSearchParams({
    documentId: documentId,
    name: displayName,
  });
  return `${baseUrl}?${queryParameters.toString()}`;
}

export function openDocumentSocket(options: OpenDocumentSocketOptions): DocumentSocket {
  const url = buildRealtimeUrl(options.documentId, options.displayName);
  const webSocket = new WebSocket(url);
  options.onStatusChange("connecting");

  // Set when we close the socket on purpose (for example when leaving the page). After that,
  // this socket must not touch the shared state any more: a newer socket may already be in use,
  // and a late "close" event from this old one would wrongly show "disconnected".
  let wasClosedOnPurpose = false;

  webSocket.addEventListener("open", () => {
    if (wasClosedOnPurpose) {
      return;
    }
    options.onStatusChange("connected");
  });

  webSocket.addEventListener("close", () => {
    if (wasClosedOnPurpose) {
      return;
    }
    options.onStatusChange("disconnected");
  });

  webSocket.addEventListener("message", (event: MessageEvent) => {
    if (wasClosedOnPurpose) {
      return;
    }
    const message = parseServerMessage(event.data);
    if (message === null) {
      return;
    }
    options.onMessage(message);
  });

  function send(message: ClientMessage) {
    // Check our own messages too. A failure here means a bug in our code, not bad input.
    const result = clientMessageSchema.safeParse(message);
    if (!result.success) {
      console.error("Not sending an invalid message", result.error, message);
      return;
    }

    if (webSocket.readyState !== WebSocket.OPEN) {
      // Not connected, so the message is dropped. Week 5 queues it and resends after reconnecting.
      return;
    }

    webSocket.send(JSON.stringify(result.data));
  }

  function close() {
    wasClosedOnPurpose = true;
    webSocket.close();
  }

  return { send, close };
}

// Turns raw text from the socket into a checked ServerMessage, or null if it is not valid.
export function parseServerMessage(rawData: unknown): ServerMessage | null {
  if (typeof rawData !== "string") {
    console.warn("Ignoring a non-text WebSocket message");
    return null;
  }

  let json: unknown;
  try {
    json = JSON.parse(rawData);
  } catch {
    console.warn("Ignoring a WebSocket message that is not JSON", rawData);
    return null;
  }

  const result = serverMessageSchema.safeParse(json);
  if (!result.success) {
    console.warn("Ignoring a WebSocket message that does not match the protocol", result.error, json);
    return null;
  }

  return result.data;
}
