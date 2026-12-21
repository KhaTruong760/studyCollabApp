import { ApiError, apiFetch } from "@/lib/api/client";
import { getIdToken } from "@/lib/auth/session";

// The signed-in user's profile, as returned by GET /api/me.
export type CurrentUser = {
  userId: string;
  handle: string;
  displayName: string;
};

// Returns the signed-in user's profile, creating it on their first sign-in.
//
// GET /api/me answers 404 when the user has no profile yet. We then send the ID token
// to POST /api/me/profile, and the server creates the profile with a handle based on
// the display name in that token. Calling this again later just returns the profile.
export async function loadCurrentUser(): Promise<CurrentUser> {
  try {
    return await apiFetch<CurrentUser>("/api/me");
  } catch (error) {
    const profileIsMissing = error instanceof ApiError && error.status === 404;
    if (!profileIsMissing) {
      throw error;
    }
  }

  // The GET above already refreshed the tokens if needed, so this ID token is fresh.
  const idToken = getIdToken();
  if (idToken === null) {
    throw new ApiError(401, "You are not signed in.");
  }

  return await apiFetch<CurrentUser>("/api/me/profile", {
    method: "POST",
    body: JSON.stringify({ idToken: idToken }),
  });
}
