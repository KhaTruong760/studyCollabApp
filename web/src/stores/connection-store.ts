import { create } from "zustand";

import type { ConnectionStatus } from "@/lib/realtime/socket";

// Whether the WebSocket is connected. Shown in the status bar.

type ConnectionState = {
  status: ConnectionStatus;
  setStatus: (status: ConnectionStatus) => void;
};

export const useConnectionStore = create<ConnectionState>()((set) => ({
  status: "connecting",

  setStatus: (status) => {
    set({ status: status });
  },
}));
