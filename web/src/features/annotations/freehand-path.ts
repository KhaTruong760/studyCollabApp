import { getStroke, type StrokeOptions } from "perfect-freehand";

import type { AnnotationKind, Point } from "@/lib/realtime/messages";

import { pagePointToPixels } from "./page-coordinates";

// Turns the points of a pen or highlighter line into an SVG path.
//
// perfect-freehand does the hard part: from the centre line the user drew, it works out
// the outline of a smooth line with a natural thickness. We then join that outline
// into an SVG path string, which a <path d="..."> element can draw.

type BuildPathOptions = {
  kind: AnnotationKind;
  points: Point[];
  // Line thickness as a fraction of the page width.
  size: number;
  pageWidth: number;
  pageHeight: number;
  // False while the user is still drawing, so the end of the line is not tapered yet.
  isFinished: boolean;
};

function getStrokeOptions(kind: AnnotationKind, sizeInPixels: number, isFinished: boolean): StrokeOptions {
  if (kind === "highlight") {
    // A highlighter has the same thickness all the way along.
    return {
      size: sizeInPixels,
      thinning: 0,
      smoothing: 0.5,
      streamline: 0.5,
      simulatePressure: false,
      last: isFinished,
    };
  }

  // A pen gets thinner when moved quickly, like real ink.
  return {
    size: sizeInPixels,
    thinning: 0.5,
    smoothing: 0.5,
    streamline: 0.5,
    simulatePressure: true,
    last: isFinished,
  };
}

export function buildFreehandPath(options: BuildPathOptions): string {
  const pixelPoints = options.points.map((point) => {
    return pagePointToPixels(point, options.pageWidth, options.pageHeight);
  });

  const sizeInPixels = options.size * options.pageWidth;
  const strokeOptions = getStrokeOptions(options.kind, sizeInPixels, options.isFinished);
  const outline = getStroke(pixelPoints, strokeOptions);

  return outlineToSvgPath(outline);
}

// Joins outline points into a closed SVG path, using curves through the midpoints
// between neighbouring points so the edge looks smooth instead of jagged.
export function outlineToSvgPath(outline: number[][]): string {
  if (outline.length < 2) {
    return "";
  }

  const firstPoint = outline[0];
  const pathParts = [`M ${formatNumber(firstPoint[0])} ${formatNumber(firstPoint[1])}`];

  for (let index = 0; index < outline.length; index++) {
    const currentPoint = outline[index];
    // The last point curves back to the first one to close the shape.
    const nextPoint = outline[(index + 1) % outline.length];
    const middleX = (currentPoint[0] + nextPoint[0]) / 2;
    const middleY = (currentPoint[1] + nextPoint[1]) / 2;
    pathParts.push(
      `Q ${formatNumber(currentPoint[0])} ${formatNumber(currentPoint[1])} ${formatNumber(middleX)} ${formatNumber(middleY)}`,
    );
  }

  pathParts.push("Z");
  return pathParts.join(" ");
}

function formatNumber(value: number): string {
  return value.toFixed(2);
}
