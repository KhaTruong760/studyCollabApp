"use client";

import { useCallback, useEffect, useRef } from "react";

import type { ClientMessage, ServerMessage } from "@/lib/realtime/messages";
import { openDocumentSocket, type DocumentSocket } from "@/lib/realtime/socket";
import { useAnnotationStore } from "@/stores/annotation-store";
import { useConnectionStore } from "@/stores/connection-store";
import { usePresenceStore } from "@/stores/presence-store";

// Connects to the realtime server while a document is open, and copies every incoming
// message into the stores. Returns a function for sending messages.
export function useDocumentSocket(documentId: string): (message: ClientMessage) => void {
  const socketRef = useRef<DocumentSocket | null>(null);

  useEffect(() => {
    const socket = openDocumentSocket({
      documentId: documentId,
      displayName: makeGuestName(),
      onMessage: handleServerMessage,
      onStatusChange: (status) => {
        useConnectionStore.getState().setStatus(status);
      },
    });
    socketRef.current = socket;

    // Runs when the user leaves the document: disconnect and forget this document's data.
    return () => {
      socket.close();
      socketRef.current = null;
      usePresenceStore.getState().reset();
      useAnnotationStore.getState().replaceAll([]);
    };
  }, [documentId]);

  const send = useCallback((message: ClientMessage) => {
    if (socketRef.current === null) {
      return;
    }
    socketRef.current.send(message);
  }, []);

  return send;
}

// Until accounts exist (week 3), each browser tab gets a made-up name like "Guest 4821".
function makeGuestName(): string {
  const randomNumber = Math.floor(1000 + Math.random() * 9000);
  return `Guest ${randomNumber}`;
}

// Applies one message from the server to the stores. The UI re-renders from the stores.
function handleServerMessage(message: ServerMessage) {
  const presence = usePresenceStore.getState();
  const annotationStore = useAnnotationStore.getState();

  switch (message.type) {
    case "welcome":
      presence.setWelcome(message.you, message.participants);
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

    case "error":
      console.warn("Realtime server reported an error:", message.message);
      break;
  }
}
