"use client";

import { Highlighter, PenLine } from "lucide-react";

import { Button } from "@/components/ui/button";
import { cn } from "@/lib/utils";
import { getActiveColor, HIGHLIGHTER_COLORS, PEN_COLORS, useToolStore } from "@/stores/tool-store";

// Tool buttons (pen, highlighter) and colour swatches for the active tool.
// More tools (select, text, sticky note, eraser) arrive in week 5.
export function EditorToolbar() {
  const tool = useToolStore((state) => state.tool);
  const setTool = useToolStore((state) => state.setTool);
  const setColor = useToolStore((state) => state.setColor);
  const activeColor = useToolStore(getActiveColor);

  let colorChoices = PEN_COLORS;
  if (tool === "highlighter") {
    colorChoices = HIGHLIGHTER_COLORS;
  }

  return (
    <div className="flex items-center gap-1">
      <Button
        variant={tool === "pen" ? "secondary" : "ghost"}
        size="icon"
        aria-label="Pen"
        aria-pressed={tool === "pen"}
        onClick={() => setTool("pen")}
      >
        <PenLine />
      </Button>
      <Button
        variant={tool === "highlighter" ? "secondary" : "ghost"}
        size="icon"
        aria-label="Highlighter"
        aria-pressed={tool === "highlighter"}
        onClick={() => setTool("highlighter")}
      >
        <Highlighter />
      </Button>

      <div className="mx-2 h-6 w-px bg-border" />

      {colorChoices.map((color) => {
        const isActive = color === activeColor;
        return (
          <button
            key={color}
            type="button"
            aria-label={`Colour ${color}`}
            aria-pressed={isActive}
            className={cn(
              "size-6 rounded-full border-2 transition-transform hover:scale-110",
              isActive ? "border-foreground" : "border-transparent",
            )}
            style={{ backgroundColor: color }}
            onClick={() => setColor(color)}
          />
        );
      })}
    </div>
  );
}
