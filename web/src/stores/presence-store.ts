import { create } from "zustand";

import type { Participant, RoomRole } from "@/lib/realtime/messages";

// Who is looking at the document right now, and where their cursors are.
// This is temporary "presence" data: it is never saved, only passed between browsers.

export type CursorPosition = {
  page: number;
  x: number;
  y: number;
};

type PresenceState = {
  // The participant this browser is connected as. Null until the server says hello.
  me: Participant | null;
  // What I may do in this room. Null until the server says hello.
  myRole: RoomRole | null;
  // Everyone connected, including me, keyed by user ID.
  participants: Record<string, Participant>;
  // The last known cursor of each other participant, keyed by user ID.
  cursors: Record<string, CursorPosition>;

  setWelcome: (me: Participant, myRole: RoomRole, participants: Participant[]) => void;
  setMyRole: (myRole: RoomRole) => void;
  addParticipant: (participant: Participant) => void;
  removeParticipant: (userId: string) => void;
  moveCursor: (userId: string, position: CursorPosition) => void;
  hideCursor: (userId: string) => void;
  reset: () => void;
};

export const usePresenceStore = create<PresenceState>()((set) => ({
  me: null,
  myRole: null,
  participants: {},
  cursors: {},

  setWelcome: (me, myRole, participants) => {
    const participantsById: Record<string, Participant> = {};
    for (const participant of participants) {
      participantsById[participant.userId] = participant;
    }
    set({ me: me, myRole: myRole, participants: participantsById, cursors: {} });
  },

  setMyRole: (myRole) => {
    set({ myRole: myRole });
  },

  addParticipant: (participant) => {
    set((state) => ({
      participants: { ...state.participants, [participant.userId]: participant },
    }));
  },

  removeParticipant: (userId) => {
    set((state) => {
      const remainingParticipants = { ...state.participants };
      delete remainingParticipants[userId];
      const remainingCursors = { ...state.cursors };
      delete remainingCursors[userId];
      return { participants: remainingParticipants, cursors: remainingCursors };
    });
  },

  moveCursor: (userId, position) => {
    set((state) => ({
      cursors: { ...state.cursors, [userId]: position },
    }));
  },

  hideCursor: (userId) => {
    set((state) => {
      const remainingCursors = { ...state.cursors };
      delete remainingCursors[userId];
      return { cursors: remainingCursors };
    });
  },

  reset: () => {
    set({ me: null, myRole: null, participants: {}, cursors: {} });
  },
}));
