import { create } from "zustand";

// Which drawing tool and colour the user has picked in the toolbar.
// Only this browser sees it; it is never sent to the server.

export type Tool = "pen" | "highlighter";

export const PEN_COLORS = ["#1f2937", "#dc2626", "#2563eb", "#16a34a"];
export const HIGHLIGHTER_COLORS = ["#facc15", "#4ade80", "#f472b6", "#60a5fa"];

type ToolState = {
  tool: Tool;
  penColor: string;
  highlighterColor: string;
  setTool: (tool: Tool) => void;
  setColor: (color: string) => void;
};

export const useToolStore = create<ToolState>()((set, get) => ({
  tool: "pen",
  penColor: PEN_COLORS[0],
  highlighterColor: HIGHLIGHTER_COLORS[0],

  setTool: (tool) => {
    set({ tool: tool });
  },

  // Sets the colour of whichever tool is active, so each tool remembers its own colour.
  setColor: (color) => {
    if (get().tool === "pen") {
      set({ penColor: color });
    } else {
      set({ highlighterColor: color });
    }
  },
}));

export function getActiveColor(state: ToolState): string {
  if (state.tool === "pen") {
    return state.penColor;
  }
  return state.highlighterColor;
}
