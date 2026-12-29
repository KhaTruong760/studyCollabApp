import { describe, expect, it, vi } from "vitest";

import { buildRealtimeUrl, buildSubprotocols, parseServerMessage } from "@/lib/realtime/socket";

describe("buildRealtimeUrl", () => {
  it("puts the room ID and the encoded document ID in the query string", () => {
    const url = buildRealtimeUrl("room-1", "doc & 1");

    expect(url).toBe("ws://localhost:8081/ws?roomId=room-1&documentId=doc+%26+1");
  });
});

describe("buildSubprotocols", () => {
  it("sends the access token next to the real protocol", () => {
    expect(buildSubprotocols("abc.def.ghi")).toEqual(["studycollab", "bearer.abc.def.ghi"]);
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
