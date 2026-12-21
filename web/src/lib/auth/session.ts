import { refreshTokens, type CognitoTokens } from "@/lib/auth/cognito";

// Keeps the signed-in user's Cognito tokens in the browser and hands out a fresh access token.
//
// The tokens live in localStorage, so the user stays signed in across tabs and reloads.
// Only the browser reads them: the Spring API gets the access token in the Authorization header.

const STORAGE_KEY = "studycollab.session";

// Refresh a little before the access token actually expires, so a request
// that is already on its way does not arrive with an expired token.
const REFRESH_MARGIN_MS = 60 * 1000;

export type StoredSession = {
  accessToken: string;
  idToken: string;
  refreshToken: string;
  // When the access token expires, in milliseconds since 1970 (like Date.now()).
  expiresAt: number;
};

export function saveSession(tokens: CognitoTokens): void {
  const session: StoredSession = {
    accessToken: tokens.accessToken,
    idToken: tokens.idToken,
    refreshToken: tokens.refreshToken,
    expiresAt: Date.now() + tokens.expiresInSeconds * 1000,
  };
  window.localStorage.setItem(STORAGE_KEY, JSON.stringify(session));
}

export function loadSession(): StoredSession | null {
  const storedText = window.localStorage.getItem(STORAGE_KEY);
  if (storedText === null) {
    return null;
  }

  try {
    return JSON.parse(storedText) as StoredSession;
  } catch {
    // Someone edited the stored value by hand. Treat it as signed out.
    clearSession();
    return null;
  }
}

export function clearSession(): void {
  window.localStorage.removeItem(STORAGE_KEY);
}

export function isSignedIn(): boolean {
  return loadSession() !== null;
}

export function signOut(): void {
  clearSession();
}

// Returns an access token that is valid for at least another minute, refreshing it if needed.
// Returns null when the user is not signed in or the refresh token no longer works
// (for example, it expired). The caller should then send the user to /sign-in.
export async function getAccessToken(): Promise<string | null> {
  const session = loadSession();
  if (session === null) {
    return null;
  }

  const refreshDeadline = session.expiresAt - REFRESH_MARGIN_MS;
  if (Date.now() < refreshDeadline) {
    return session.accessToken;
  }

  try {
    const newTokens = await refreshTokens(session.refreshToken);
    saveSession(newTokens);
    return newTokens.accessToken;
  } catch {
    clearSession();
    return null;
  }
}

// The raw ID token. The API needs it once, to create the user's profile on their first sign-in.
// Call getAccessToken() first if the session might be old: it also refreshes the ID token.
export function getIdToken(): string | null {
  const session = loadSession();
  if (session === null) {
    return null;
  }
  return session.idToken;
}

// The display name the user chose at sign-up. Cognito puts it in the ID token's "name" claim.
export function getDisplayName(): string | null {
  const session = loadSession();
  if (session === null) {
    return null;
  }

  const claims = decodeJwtPayload(session.idToken);
  if (typeof claims.name === "string") {
    return claims.name;
  }
  return null;
}

// Reads the claims in the middle part of a JWT. This does NOT check the signature:
// it is only for showing things like the user's name. The server checks the signature.
export function decodeJwtPayload(token: string): Record<string, unknown> {
  const parts = token.split(".");
  if (parts.length !== 3) {
    return {};
  }

  // JWTs use "base64url": "-" and "_" instead of "+" and "/", and no "=" padding.
  const base64 = parts[1].replace(/-/g, "+").replace(/_/g, "/");
  const paddingLength = (4 - (base64.length % 4)) % 4;
  const paddedBase64 = base64 + "=".repeat(paddingLength);

  try {
    const binaryText = window.atob(paddedBase64);
    const bytes = Uint8Array.from(binaryText, (character) => character.charCodeAt(0));
    const jsonText = new TextDecoder().decode(bytes);
    return JSON.parse(jsonText) as Record<string, unknown>;
  } catch {
    return {};
  }
}
