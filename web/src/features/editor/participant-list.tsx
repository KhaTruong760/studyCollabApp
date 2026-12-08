"use client";

import { usePresenceStore } from "@/stores/presence-store";

// Everyone viewing this document, each with their cursor colour.
export function ParticipantList() {
  const participants = usePresenceStore((state) => state.participants);
  const me = usePresenceStore((state) => state.me);

  const participantList = Object.values(participants);

  return (
    <ul className="flex items-center gap-3 text-sm" aria-label="People viewing this document">
      {participantList.map((participant) => {
        const isMe = me !== null && participant.userId === me.userId;
        return (
          <li key={participant.userId} className="flex items-center gap-1.5">
            <span className="size-2.5 rounded-full" style={{ backgroundColor: participant.color }} />
            <span>
              {participant.name}
              {isMe && <span className="text-muted-foreground"> (you)</span>}
            </span>
          </li>
        );
      })}
    </ul>
  );
}
