import type { Annotation } from "@/lib/realtime/messages";

import { buildFreehandPath } from "./freehand-path";

type HighlightProps = {
  annotation: Annotation;
  pageWidth: number;
  pageHeight: number;
  // False while the user is still drawing this line.
  isFinished: boolean;
};

// A highlighter line. It is see-through, and "multiply" blending darkens the colour
// underneath instead of covering it, so the text below stays readable.
export function Highlight({ annotation, pageWidth, pageHeight, isFinished }: HighlightProps) {
  const path = buildFreehandPath({
    kind: "highlight",
    points: annotation.points,
    size: annotation.size,
    pageWidth: pageWidth,
    pageHeight: pageHeight,
    isFinished: isFinished,
  });

  return <path d={path} fill={annotation.color} fillOpacity={0.45} style={{ mixBlendMode: "multiply" }} />;
}
