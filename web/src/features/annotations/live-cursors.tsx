"use client";

import type { Point } from "@/lib/realtime/messages";
import { usePresenceStore } from "@/stores/presence-store";

import { pagePointToPixels } from "./page-coordinates";

type LiveCursorsProps = {
  pageNumber: number;
  width: number;
  height: number;
};

// Shows where everyone else's mouse is on the current page, with their name.
export function LiveCursors({ pageNumber, width, height }: LiveCursorsProps) {
  const cursors = usePresenceStore((state) => state.cursors);
  const participants = usePresenceStore((state) => state.participants);

  const visibleCursors = [];
  for (const [userId, position] of Object.entries(cursors)) {
    // Each person reads the document on their own; only show people on the same page as me.
    if (position.page !== pageNumber) {
      continue;
    }
    const participant = participants[userId];
    if (participant === undefined) {
      continue;
    }

    const pagePoint: Point = [position.x, position.y];
    const [pixelX, pixelY] = pagePointToPixels(pagePoint, width, height);
    visibleCursors.push({ userId: userId, name: participant.name, color: participant.color, pixelX, pixelY });
  }

  return (
    // pointer-events-none lets clicks pass through to the drawing layer underneath.
    <div className="pointer-events-none absolute inset-0">
      {visibleCursors.map((cursor) => (
        <div
          key={cursor.userId}
          className="absolute top-0 left-0 transition-transform duration-75 ease-linear"
          style={{ transform: `translate(${cursor.pixelX}px, ${cursor.pixelY}px)` }}
        >
          <svg width="16" height="20" viewBox="0 0 16 20" aria-hidden="true">
            <path d="M1 1 L1 16 L5 12 L8 19 L11 18 L8 11 L14 11 Z" fill={cursor.color} stroke="white" strokeWidth="1.5" />
          </svg>
          <span
            className="ml-3 rounded px-1.5 py-0.5 text-xs whitespace-nowrap text-white"
            style={{ backgroundColor: cursor.color }}
          >
            {cursor.name}
          </span>
        </div>
      ))}
    </div>
  );
}
