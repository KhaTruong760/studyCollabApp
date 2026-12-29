import { describe, expect, it } from "vitest";

import { clientMessageSchema, serverMessageSchema } from "@/lib/realtime/messages";

const validStroke = {
  id: "stroke-1",
  kind: "stroke",
  page: 1,
  color: "#1f2937",
  size: 0.004,
  points: [
    [0.1, 0.2],
    [0.15, 0.25],
  ],
};

describe("clientMessageSchema", () => {
  it("accepts a valid create_annotation message", () => {
    const result = clientMessageSchema.safeParse({
      type: "create_annotation",
      opId: "op-1",
      annotation: validStroke,
    });

    expect(result.success).toBe(true);
  });

  it("rejects a create_annotation message without an opId", () => {
    const result = clientMessageSchema.safeParse({
      type: "create_annotation",
      annotation: validStroke,
    });

    expect(result.success).toBe(false);
  });

  it("rejects points outside the page", () => {
    const strokeOffThePage = { ...validStroke, points: [[1.5, 0.2]] };

    const result = clientMessageSchema.safeParse({
      type: "create_annotation",
      opId: "op-1",
      annotation: strokeOffThePage,
    });

    expect(result.success).toBe(false);
  });

  it("rejects an unknown annotation kind", () => {
    const sticker = { ...validStroke, kind: "sticker" };

    const result = clientMessageSchema.safeParse({
      type: "create_annotation",
      opId: "op-1",
      annotation: sticker,
    });

    expect(result.success).toBe(false);
  });

  it("accepts an update that changes only the colour", () => {
    const result = clientMessageSchema.safeParse({
      type: "update_annotation",
      opId: "op-2",
      annotationId: "stroke-1",
      changes: { color: "#dc2626" },
    });

    expect(result.success).toBe(true);
  });

  it("rejects an unknown message type", () => {
    const result = clientMessageSchema.safeParse({ type: "launch_rocket" });

    expect(result.success).toBe(false);
  });
});

describe("serverMessageSchema", () => {
  it("accepts a welcome message", () => {
    const you = { userId: "user-1", name: "Guest 1234", color: "#e11d48" };

    const result = serverMessageSchema.safeParse({
      type: "welcome",
      you: you,
      role: "EDITOR",
      participants: [you],
      annotations: [validStroke],
    });

    expect(result.success).toBe(true);
  });

  it("rejects a role_changed message with an unknown role", () => {
    const result = serverMessageSchema.safeParse({ type: "role_changed", role: "ADMIN" });

    expect(result.success).toBe(false);
  });

  it("accepts a cursor_moved message", () => {
    const result = serverMessageSchema.safeParse({
      type: "cursor_moved",
      userId: "user-2",
      page: 3,
      x: 0.5,
      y: 0.75,
    });

    expect(result.success).toBe(true);
  });

  it("rejects an annotation_created message without the annotation", () => {
    const result = serverMessageSchema.safeParse({
      type: "annotation_created",
      opId: "op-1",
      userId: "user-2",
    });

    expect(result.success).toBe(false);
  });
});
