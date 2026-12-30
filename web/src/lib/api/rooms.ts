import { apiFetch } from "@/lib/api/client";
import type { RoomRole } from "@/lib/realtime/messages";

// Calls to the room and invite endpoints. The types match RoomResponses.java on the server.

export type RoomSummary = {
  id: string;
  name: string;
  myRole: RoomRole;
};

export type RoomMember = {
  userId: string;
  handle: string;
  displayName: string;
  role: RoomRole;
};

export type RoomDetails = {
  id: string;
  name: string;
  myRole: RoomRole;
  members: RoomMember[];
};

// A link can make people editors or viewers, but never owners.
export type InviteRole = "EDITOR" | "VIEWER";

export type CreatedInvite = {
  token: string;
  role: InviteRole;
  // An ISO date, such as "2027-01-05T10:00:00Z".
  expiresAt: string;
};

export type InvitePreview = {
  roomName: string;
  invitedByName: string;
  role: InviteRole;
  memberNames: string[];
  expiresAt: string;
};

export async function listMyRooms(): Promise<RoomSummary[]> {
  return await apiFetch<RoomSummary[]>("/api/rooms");
}

export async function getRoom(roomId: string): Promise<RoomDetails> {
  return await apiFetch<RoomDetails>(`/api/rooms/${encodeURIComponent(roomId)}`);
}

export async function createRoom(name: string): Promise<RoomDetails> {
  return await apiFetch<RoomDetails>("/api/rooms", {
    method: "POST",
    body: JSON.stringify({ name: name }),
  });
}

export async function createInvite(roomId: string, role: InviteRole): Promise<CreatedInvite> {
  return await apiFetch<CreatedInvite>(`/api/rooms/${encodeURIComponent(roomId)}/invites`, {
    method: "POST",
    body: JSON.stringify({ role: role }),
  });
}

export async function previewInvite(token: string): Promise<InvitePreview> {
  return await apiFetch<InvitePreview>(`/api/invites/${encodeURIComponent(token)}`);
}

// Joins the room. Safe to call again: existing members just get the room back.
export async function acceptInvite(token: string): Promise<RoomDetails> {
  return await apiFetch<RoomDetails>(`/api/invites/${encodeURIComponent(token)}/accept`, {
    method: "POST",
  });
}
