import { describe, expect, it, vi } from "vitest";

import { buildRealtimeUrl, parseServerMessage } from "@/lib/realtime/socket";

describe("buildRealtimeUrl", () => {
  it("puts the document ID and an encoded name in the query string", () => {
    const url = buildRealtimeUrl("doc-1", "Guest & Co");

    expect(url).toBe("ws://localhost:8081/ws?documentId=doc-1&name=Guest+%26+Co");
  });
});

describe("parseServerMessage", () => {
  it("returns the message when it matches the protocol", () => {
    const message = parseServerMessage('{"type": "cursor_left", "userId": "user-2"}');

    expect(message).toEqual({ type: "cursor_left", userId: "user-2" });
  });

  it("returns null for text that is not JSON", () => {
    vi.spyOn(console, "warn").mockImplementation(() => {});

    expect(parseServerMessage("not json")).toBeNull();
  });

  it("returns null for JSON that does not match the protocol", () => {
    vi.spyOn(console, "warn").mockImplementation(() => {});

    expect(parseServerMessage('{"type": "cursor_left"}')).toBeNull();
  });
});
