import type { Annotation } from "@/lib/realtime/messages";

import { buildFreehandPath } from "./freehand-path";

type StrokeProps = {
  annotation: Annotation;
  pageWidth: number;
  pageHeight: number;
  // False while the user is still drawing this line.
  isFinished: boolean;
};

// A pen line, drawn as a filled SVG shape.
export function Stroke({ annotation, pageWidth, pageHeight, isFinished }: StrokeProps) {
  const path = buildFreehandPath({
    kind: "stroke",
    points: annotation.points,
    size: annotation.size,
    pageWidth: pageWidth,
    pageHeight: pageHeight,
    isFinished: isFinished,
  });

  return <path d={path} fill={annotation.color} />;
}
