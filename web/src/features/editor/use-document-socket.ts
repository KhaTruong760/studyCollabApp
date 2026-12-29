"use client";

import { useCallback, useEffect, useRef } from "react";

import { getAccessToken } from "@/lib/auth/session";
import type { ClientMessage, ServerMessage } from "@/lib/realtime/messages";
import { openDocumentSocket, type ConnectionStatus, type DocumentSocket } from "@/lib/realtime/socket";
import { useAnnotationStore } from "@/stores/annotation-store";
import { useConnectionStore } from "@/stores/connection-store";
import { usePresenceStore } from "@/stores/presence-store";

// Connects to the realtime server while a document is open, and copies every incoming
// message into the stores. Returns a function for sending messages.
export function useDocumentSocket(roomId: string, documentId: string): (message: ClientMessage) => void {
  const socketRef = useRef<DocumentSocket | null>(null);

  useEffect(() => {
    // Getting the token can take a moment, and the user may leave the document before it is ready.
    let hasLeft = false;

    async function connect() {
      useConnectionStore.getState().setStatus("connecting");
      const accessToken = await getAccessToken();
      if (hasLeft) {
        return;
      }
      if (accessToken === null) {
        useConnectionStore.getState().setStatus("disconnected");
        return;
      }

      socketRef.current = openDocumentSocket({
        roomId: roomId,
        documentId: documentId,
        accessToken: accessToken,
        onMessage: handleServerMessage,
        onStatusChange: handleStatusChange,
      });
    }

    void connect();

    // Runs when the user leaves the document: disconnect and forget this document's data.
    return () => {
      hasLeft = true;
      if (socketRef.current !== null) {
        socketRef.current.close();
        socketRef.current = null;
      }
      usePresenceStore.getState().reset();
      useAnnotationStore.getState().replaceAll([]);
    };
  }, [roomId, documentId]);

  const send = useCallback((message: ClientMessage) => {
    if (socketRef.current === null) {
      return;
    }
    socketRef.current.send(message);
  }, []);

  return send;
}

function handleStatusChange(status: ConnectionStatus) {
  useConnectionStore.getState().setStatus(status);

  if (status === "no_access") {
    // We are not in this room (any more), so stop showing who is here and what they drew.
    usePresenceStore.getState().reset();
    useAnnotationStore.getState().replaceAll([]);
  }
}

// Applies one message from the server to the stores. The UI re-renders from the stores.
function handleServerMessage(message: ServerMessage) {
  const presence = usePresenceStore.getState();
  const annotationStore = useAnnotationStore.getState();

  switch (message.type) {
    case "welcome":
      presence.setWelcome(message.you, message.role, message.participants);
      annotationStore.replaceAll(message.annotations);
      break;

    case "participant_joined":
      presence.addParticipant(message.participant);
      break;

    case "participant_left":
      presence.removeParticipant(message.userId);
      break;

    case "cursor_moved":
      presence.moveCursor(message.userId, { page: message.page, x: message.x, y: message.y });
      break;

    case "cursor_left":
      presence.hideCursor(message.userId);
      break;

    case "annotation_created":
      annotationStore.addAnnotation(message.annotation);
      break;

    case "annotation_updated":
      annotationStore.updateAnnotation(message.annotationId, message.changes);
      break;

    case "annotation_deleted":
      annotationStore.removeAnnotation(message.annotationId);
      break;

    case "role_changed":
      presence.setMyRole(message.role);
      break;

    case "error":
      console.warn("Realtime server reported an error:", message.message);
      break;
  }
}
