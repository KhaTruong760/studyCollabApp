import type { RoomRole } from "@/lib/realtime/messages";

// How each role is written in the UI.
export const ROLE_LABELS: Record<RoomRole, string> = {
  OWNER: "Owner",
  EDITOR: "Editor",
  VIEWER: "Viewer",
};
