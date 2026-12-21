import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import * as cognito from "@/lib/auth/cognito";
import {
  decodeJwtPayload,
  getAccessToken,
  getDisplayName,
  isSignedIn,
  loadSession,
  saveSession,
  signOut,
} from "@/lib/auth/session";

// Builds an unsigned JWT with the given claims. Good enough for code that only reads claims.
function makeFakeJwt(claims: Record<string, unknown>): string {
  const header = Buffer.from(JSON.stringify({ alg: "none" })).toString("base64url");
  const payload = Buffer.from(JSON.stringify(claims)).toString("base64url");
  return `${header}.${payload}.signature`;
}

function makeTokens(expiresInSeconds: number): cognito.CognitoTokens {
  return {
    accessToken: "access-1",
    idToken: makeFakeJwt({ name: "Lan Nguyễn" }),
    refreshToken: "refresh-1",
    expiresInSeconds: expiresInSeconds,
  };
}

beforeEach(() => {
  window.localStorage.clear();
});

afterEach(() => {
  vi.restoreAllMocks();
});

describe("saveSession and loadSession", () => {
  it("remembers the tokens until the user signs out", () => {
    expect(isSignedIn()).toBe(false);

    saveSession(makeTokens(3600));
    expect(isSignedIn()).toBe(true);
    expect(loadSession()?.accessToken).toBe("access-1");

    signOut();
    expect(isSignedIn()).toBe(false);
  });

  it("treats a corrupted stored value as signed out", () => {
    window.localStorage.setItem("studycollab.session", "{not json");

    expect(loadSession()).toBeNull();
  });
});

describe("getAccessToken", () => {
  it("returns null when nobody is signed in", async () => {
    expect(await getAccessToken()).toBeNull();
  });

  it("returns the stored token while it is still fresh", async () => {
    const refreshSpy = vi.spyOn(cognito, "refreshTokens");
    saveSession(makeTokens(3600));

    expect(await getAccessToken()).toBe("access-1");
    expect(refreshSpy).not.toHaveBeenCalled();
  });

  it("refreshes a token that is about to expire", async () => {
    saveSession(makeTokens(30));
    vi.spyOn(cognito, "refreshTokens").mockResolvedValue({
      accessToken: "access-2",
      idToken: makeFakeJwt({}),
      refreshToken: "refresh-1",
      expiresInSeconds: 3600,
    });

    expect(await getAccessToken()).toBe("access-2");
    expect(loadSession()?.accessToken).toBe("access-2");
  });

  it("signs the user out when the refresh fails", async () => {
    saveSession(makeTokens(30));
    vi.spyOn(cognito, "refreshTokens").mockRejectedValue(new cognito.CognitoError("NotAuthorizedException", "expired"));

    expect(await getAccessToken()).toBeNull();
    expect(isSignedIn()).toBe(false);
  });
});

describe("getDisplayName", () => {
  it("reads the name claim from the ID token, including non-ASCII letters", () => {
    saveSession(makeTokens(3600));

    expect(getDisplayName()).toBe("Lan Nguyễn");
  });
});

describe("decodeJwtPayload", () => {
  it("returns an empty object for text that is not a JWT", () => {
    expect(decodeJwtPayload("not-a-jwt")).toEqual({});
  });
});
