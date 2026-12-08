import { describe, expect, it } from "vitest";

import { pagePointToPixels, screenToPagePoint } from "./page-coordinates";

// A page drawn 800 x 1000 pixels, starting 100px from the left and 50px from the top of the window.
const pageRect = { left: 100, top: 50, width: 800, height: 1000 };

describe("screenToPagePoint", () => {
  it("turns the centre of the page into 0.5, 0.5", () => {
    const point = screenToPagePoint(500, 550, pageRect);

    expect(point).toEqual([0.5, 0.5]);
  });

  it("turns the top-left corner into 0, 0", () => {
    const point = screenToPagePoint(100, 50, pageRect);

    expect(point).toEqual([0, 0]);
  });

  it("pulls positions outside the page back to the edge", () => {
    const point = screenToPagePoint(2000, -300, pageRect);

    expect(point).toEqual([1, 0]);
  });

  it("rounds to 4 decimal places", () => {
    const point = screenToPagePoint(100 + 800 / 3, 50, pageRect);

    expect(point).toEqual([0.3333, 0]);
  });
});

describe("pagePointToPixels", () => {
  it("puts the same page point on the same spot of the page at any zoom", () => {
    const point: [number, number] = [0.25, 0.5];

    expect(pagePointToPixels(point, 800, 1000)).toEqual([200, 500]);
    expect(pagePointToPixels(point, 1600, 2000)).toEqual([400, 1000]);
  });
});
