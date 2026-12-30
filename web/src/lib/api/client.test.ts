import { afterEach, describe, expect, it, vi } from "vitest";

import { ApiError, apiFetch, getApiErrorMessage } from "@/lib/api/client";
import * as session from "@/lib/auth/session";

afterEach(() => {
  vi.restoreAllMocks();
  vi.unstubAllGlobals();
});

async function catchApiFetchError(response: Response): Promise<unknown> {
  vi.spyOn(session, "getAccessToken").mockResolvedValue("access-token-1");
  vi.stubGlobal("fetch", vi.fn().mockResolvedValue(response));
  try {
    await apiFetch("/api/rooms");
  } catch (error) {
    return error;
  }
  throw new Error("Expected apiFetch to fail");
}

describe("API errors", () => {
  it("show the explanation the server sent", async () => {
    const response = new Response('{"message": "Enter a room name"}', { status: 400 });

    const error = await catchApiFetchError(response);

    expect((error as ApiError).status).toBe(400);
    expect(getApiErrorMessage(error)).toBe("Enter a room name");
  });

  it("show a general message when the body is not JSON", async () => {
    const error = await catchApiFetchError(new Response("Bad gateway", { status: 502 }));

    expect(getApiErrorMessage(error)).toBe("Something went wrong. Please try again.");
  });
});
