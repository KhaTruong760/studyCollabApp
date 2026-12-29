import { cn } from "@/lib/utils";

import type { ConnectionStatus } from "@/lib/realtime/socket";

type StatusBarProps = {
  connectionStatus: ConnectionStatus;
};

const STATUS_LABELS: Record<ConnectionStatus, string> = {
  connecting: "Connecting…",
  connected: "Connected",
  disconnected: "Offline. Reload the page to reconnect",
  no_access: "You don't have access to this room",
};

const STATUS_DOT_COLORS: Record<ConnectionStatus, string> = {
  connecting: "bg-amber-500",
  connected: "bg-green-500",
  disconnected: "bg-red-500",
  no_access: "bg-red-500",
};

// The thin bar at the bottom of the room that shows whether we are connected.
// Saving status ("All changes saved") is added in week 4, when annotations are saved.
export function StatusBar({ connectionStatus }: StatusBarProps) {
  return (
    <footer className="flex items-center gap-2 border-t px-4 py-1.5 text-xs text-muted-foreground">
      <span className={cn("size-2 rounded-full", STATUS_DOT_COLORS[connectionStatus])} />
      <span role="status">{STATUS_LABELS[connectionStatus]}</span>
    </footer>
  );
}
