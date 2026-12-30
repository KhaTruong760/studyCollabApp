import { describe, expect, it } from "vitest";

import { addNextPath, readNextPath } from "@/lib/auth/next-path";

describe("addNextPath and readNextPath", () => {
  it("bring the visitor back to the page they wanted", () => {
    const signInPath = addNextPath("/sign-in", "/invite/abc");
    const queryString = signInPath.replace("/sign-in", "");

    expect(readNextPath(queryString)).toBe("/invite/abc");
  });

  it("leave the URL alone when the visitor wanted the home page", () => {
    expect(addNextPath("/sign-in", "/")).toBe("/sign-in");
  });
});

describe("readNextPath", () => {
  it("goes home when there is no next path", () => {
    expect(readNextPath("")).toBe("/");
  });

  it.each([
    "https://evil.example",
    "//evil.example",
    "/\\evil.example",
    "/\t/evil.example",
    "javascript:alert(1)",
  ])("refuses to leave our site: %s", (dangerousPath) => {
    const queryString = "?" + new URLSearchParams({ next: dangerousPath }).toString();

    expect(readNextPath(queryString)).toBe("/");
  });
});
