import { describe, expect, it } from "vitest";

import { buildFreehandPath, outlineToSvgPath } from "./freehand-path";

describe("outlineToSvgPath", () => {
  it("returns an empty path when there are too few points", () => {
    expect(outlineToSvgPath([])).toBe("");
    expect(outlineToSvgPath([[1, 1]])).toBe("");
  });

  it("starts at the first point and closes the shape", () => {
    const path = outlineToSvgPath([
      [0, 0],
      [10, 0],
      [10, 10],
    ]);

    expect(path.startsWith("M 0.00 0.00")).toBe(true);
    expect(path.endsWith("Z")).toBe(true);
  });
});

describe("buildFreehandPath", () => {
  it("builds a path for a pen line", () => {
    const path = buildFreehandPath({
      kind: "stroke",
      points: [
        [0.1, 0.1],
        [0.2, 0.15],
        [0.3, 0.2],
      ],
      size: 0.004,
      pageWidth: 800,
      pageHeight: 1000,
      isFinished: true,
    });

    expect(path.startsWith("M ")).toBe(true);
    expect(path.endsWith("Z")).toBe(true);
  });
});
