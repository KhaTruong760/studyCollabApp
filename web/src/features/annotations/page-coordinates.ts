import type { Point } from "@/lib/realtime/messages";

// Converts between screen pixels and page-relative positions.
//
// A page-relative position is a fraction of the page: x = 0 is the left edge, x = 1 the
// right edge, y = 0 the top and y = 1 the bottom. We save and send positions in this form,
// so a stroke drawn on a small laptop screen lands on the same words on a large monitor.

// The part of the browser window the page occupies, as returned by element.getBoundingClientRect().
export type PageRect = {
  left: number;
  top: number;
  width: number;
  height: number;
};

// 4 decimal places is under a quarter of a pixel even on a very large page, and keeps messages small.
const DECIMAL_PLACES = 4;

function clampBetweenZeroAndOne(value: number): number {
  if (value < 0) {
    return 0;
  }
  if (value > 1) {
    return 1;
  }
  return value;
}

function roundToDecimalPlaces(value: number): number {
  const factor = Math.pow(10, DECIMAL_PLACES);
  return Math.round(value * factor) / factor;
}

// Mouse position on screen → position on the page (0 to 1).
// Positions outside the page are pulled back to the nearest edge.
export function screenToPagePoint(clientX: number, clientY: number, pageRect: PageRect): Point {
  const pixelsFromLeft = clientX - pageRect.left;
  const pixelsFromTop = clientY - pageRect.top;

  const relativeX = clampBetweenZeroAndOne(pixelsFromLeft / pageRect.width);
  const relativeY = clampBetweenZeroAndOne(pixelsFromTop / pageRect.height);

  return [roundToDecimalPlaces(relativeX), roundToDecimalPlaces(relativeY)];
}

// Position on the page (0 to 1) → pixels on the page as it is drawn right now.
export function pagePointToPixels(point: Point, pageWidth: number, pageHeight: number): [number, number] {
  const pixelX = point[0] * pageWidth;
  const pixelY = point[1] * pageHeight;
  return [pixelX, pixelY];
}
