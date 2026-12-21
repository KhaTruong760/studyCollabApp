import { afterEach, describe, expect, it, vi } from "vitest";

import * as client from "@/lib/api/client";
import { loadCurrentUser, type CurrentUser } from "@/lib/api/current-user";
import * as session from "@/lib/auth/session";

const ALICE: CurrentUser = {
  userId: "7c9e6679-7425-40de-944b-e07fc1f90ae7",
  handle: "alice",
  displayName: "Alice",
};

afterEach(() => {
  vi.restoreAllMocks();
});

describe("loadCurrentUser", () => {
  it("returns the profile when the user already has one", async () => {
    const apiFetchMock = vi.spyOn(client, "apiFetch").mockResolvedValue(ALICE);

    const currentUser = await loadCurrentUser();

    expect(currentUser).toEqual(ALICE);
    expect(apiFetchMock).toHaveBeenCalledTimes(1);
    expect(apiFetchMock).toHaveBeenCalledWith("/api/me");
  });

  it("creates the profile with the ID token on the first sign-in", async () => {
    const apiFetchMock = vi
      .spyOn(client, "apiFetch")
      .mockRejectedValueOnce(new client.ApiError(404, "no profile"))
      .mockResolvedValueOnce(ALICE);
    vi.spyOn(session, "getIdToken").mockReturnValue("id-token-1");

    const currentUser = await loadCurrentUser();

    expect(currentUser).toEqual(ALICE);
    expect(apiFetchMock).toHaveBeenLastCalledWith("/api/me/profile", {
      method: "POST",
      body: JSON.stringify({ idToken: "id-token-1" }),
    });
  });

  it("passes on other errors without trying to create a profile", async () => {
    const apiFetchMock = vi.spyOn(client, "apiFetch").mockRejectedValue(new client.ApiError(500, "server error"));

    await expect(loadCurrentUser()).rejects.toThrow("server error");
    expect(apiFetchMock).toHaveBeenCalledTimes(1);
  });
});
