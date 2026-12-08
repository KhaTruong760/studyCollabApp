"use client";

import { ZoomIn, ZoomOut } from "lucide-react";

import { Button } from "@/components/ui/button";

export const ZOOM_LEVELS = [0.5, 0.75, 1, 1.25, 1.5, 2];

type ZoomControlsProps = {
  zoom: number;
  onZoomChange: (zoom: number) => void;
};

// Zoom out / in buttons that step through ZOOM_LEVELS.
// Each person zooms on their own; annotations stay in place because they use page-relative positions.
export function ZoomControls({ zoom, onZoomChange }: ZoomControlsProps) {
  const currentIndex = ZOOM_LEVELS.indexOf(zoom);
  const canZoomOut = currentIndex > 0;
  const canZoomIn = currentIndex < ZOOM_LEVELS.length - 1;
  const zoomPercent = Math.round(zoom * 100);

  return (
    <div className="flex items-center gap-1">
      <Button
        variant="ghost"
        size="icon-sm"
        aria-label="Zoom out"
        disabled={!canZoomOut}
        onClick={() => onZoomChange(ZOOM_LEVELS[currentIndex - 1])}
      >
        <ZoomOut />
      </Button>
      <span className="min-w-12 text-center text-sm tabular-nums">{zoomPercent}%</span>
      <Button
        variant="ghost"
        size="icon-sm"
        aria-label="Zoom in"
        disabled={!canZoomIn}
        onClick={() => onZoomChange(ZOOM_LEVELS[currentIndex + 1])}
      >
        <ZoomIn />
      </Button>
    </div>
  );
}
