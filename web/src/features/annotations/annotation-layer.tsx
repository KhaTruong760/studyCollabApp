"use client";

import { useState } from "react";

import type { Annotation, AnnotationKind, Point } from "@/lib/realtime/messages";
import { cn } from "@/lib/utils";
import { useAnnotationStore } from "@/stores/annotation-store";
import { getActiveColor, useToolStore, type Tool } from "@/stores/tool-store";

import { Highlight } from "./highlight";
import { screenToPagePoint } from "./page-coordinates";
import { Stroke } from "./stroke";

// Line thickness as a fraction of the page width (0.004 is about 3px on an 800px page).
const PEN_SIZE = 0.004;
const HIGHLIGHTER_SIZE = 0.025;

// Matches the limit in the message protocol, so a very long line is never rejected.
const MAX_POINTS_PER_LINE = 5000;

type AnnotationLayerProps = {
  pageNumber: number;
  width: number;
  height: number;
  canEdit: boolean;
  onAnnotationCreated: (annotation: Annotation) => void;
  onCursorMove: (point: Point) => void;
  onCursorLeave: () => void;
};

// A transparent SVG laid exactly over the PDF page. It shows every annotation on this page
// and turns mouse, pen or finger movement into new pen and highlighter lines.
export function AnnotationLayer({
  pageNumber,
  width,
  height,
  canEdit,
  onAnnotationCreated,
  onCursorMove,
  onCursorLeave,
}: AnnotationLayerProps) {
  const annotations = useAnnotationStore((state) => state.annotations);
  const tool = useToolStore((state) => state.tool);
  const color = useToolStore(getActiveColor);

  // The points of the line being drawn right now, or null when not drawing.
  const [draftPoints, setDraftPoints] = useState<Point[] | null>(null);

  const annotationsOnThisPage = annotations.filter((annotation) => annotation.page === pageNumber);

  function readPagePoint(event: React.PointerEvent<SVGSVGElement>): Point {
    const pageRect = event.currentTarget.getBoundingClientRect();
    return screenToPagePoint(event.clientX, event.clientY, pageRect);
  }

  function handlePointerDown(event: React.PointerEvent<SVGSVGElement>) {
    if (!canEdit) {
      return;
    }
    // Only the main mouse button, a pen tip or a finger starts a line.
    if (event.button !== 0) {
      return;
    }
    // Keep receiving pointer events even if the pointer slides off the page mid-line.
    event.currentTarget.setPointerCapture(event.pointerId);
    setDraftPoints([readPagePoint(event)]);
  }

  function handlePointerMove(event: React.PointerEvent<SVGSVGElement>) {
    const point = readPagePoint(event);
    onCursorMove(point);

    if (draftPoints === null) {
      return;
    }
    if (draftPoints.length >= MAX_POINTS_PER_LINE) {
      return;
    }
    setDraftPoints([...draftPoints, point]);
  }

  function handlePointerUp() {
    if (draftPoints === null) {
      return;
    }

    const newAnnotation: Annotation = {
      id: crypto.randomUUID(),
      kind: getAnnotationKind(tool),
      page: pageNumber,
      color: color,
      size: getToolSize(tool),
      points: draftPoints,
    };

    setDraftPoints(null);
    // Our role may have changed while the line was being drawn.
    if (!canEdit) {
      return;
    }
    onAnnotationCreated(newAnnotation);
  }

  function handlePointerCancel() {
    // The browser took the pointer away (for example a touch turned into a scroll). Drop the line.
    setDraftPoints(null);
  }

  let draftAnnotation: Annotation | null = null;
  if (draftPoints !== null) {
    draftAnnotation = {
      id: "draft",
      kind: getAnnotationKind(tool),
      page: pageNumber,
      color: color,
      size: getToolSize(tool),
      points: draftPoints,
    };
  }

  return (
    <svg
      className={cn("absolute inset-0", canEdit && "cursor-crosshair touch-none")}
      width={width}
      height={height}
      viewBox={`0 0 ${width} ${height}`}
      onPointerDown={handlePointerDown}
      onPointerMove={handlePointerMove}
      onPointerUp={handlePointerUp}
      onPointerCancel={handlePointerCancel}
      onPointerLeave={onCursorLeave}
    >
      {annotationsOnThisPage.map((annotation) => (
        <AnnotationShape
          key={annotation.id}
          annotation={annotation}
          pageWidth={width}
          pageHeight={height}
          isFinished={true}
        />
      ))}

      {draftAnnotation !== null && (
        <AnnotationShape annotation={draftAnnotation} pageWidth={width} pageHeight={height} isFinished={false} />
      )}
    </svg>
  );
}

type AnnotationShapeProps = {
  annotation: Annotation;
  pageWidth: number;
  pageHeight: number;
  isFinished: boolean;
};

// Picks the right component for each kind of annotation.
function AnnotationShape({ annotation, pageWidth, pageHeight, isFinished }: AnnotationShapeProps) {
  if (annotation.kind === "highlight") {
    return <Highlight annotation={annotation} pageWidth={pageWidth} pageHeight={pageHeight} isFinished={isFinished} />;
  }
  return <Stroke annotation={annotation} pageWidth={pageWidth} pageHeight={pageHeight} isFinished={isFinished} />;
}

function getAnnotationKind(tool: Tool): AnnotationKind {
  if (tool === "highlighter") {
    return "highlight";
  }
  return "stroke";
}

function getToolSize(tool: Tool): number {
  if (tool === "highlighter") {
    return HIGHLIGHTER_SIZE;
  }
  return PEN_SIZE;
}
