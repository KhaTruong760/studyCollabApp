import { getAccessToken } from "@/lib/auth/session";

// A small wrapper around fetch for calling the Spring API.
// It adds the signed-in user's access token, so every request is authenticated.

const DEFAULT_API_URL = "http://localhost:8080";

// Thrown when the API answers with an error status. "status" is the HTTP status code.
export class ApiError extends Error {
  status: number;
  // The explanation the server sent, such as "This room is full", or null if it sent none.
  serverMessage: string | null;

  constructor(status: number, message: string, serverMessage: string | null = null) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.serverMessage = serverMessage;
  }
}

// Turns any error from an API call into a sentence we can show to the user.
export function getApiErrorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    if (error.status === 401) {
      return "Your sign-in has expired. Please sign in again.";
    }
    if (error.serverMessage !== null) {
      return error.serverMessage;
    }
  }
  return "Something went wrong. Please try again.";
}

// Sends a request to the API and returns the JSON response.
// Example: const me = await apiFetch<CurrentUser>("/api/me");
export async function apiFetch<ResponseBody>(path: string, options: RequestInit = {}): Promise<ResponseBody> {
  const accessToken = await getAccessToken();
  if (accessToken === null) {
    throw new ApiError(401, "You are not signed in.");
  }

  const headers = new Headers(options.headers);
  headers.set("Authorization", `Bearer ${accessToken}`);
  if (options.body !== undefined && !headers.has("Content-Type")) {
    headers.set("Content-Type", "application/json");
  }

  const baseUrl = process.env.NEXT_PUBLIC_API_URL ?? DEFAULT_API_URL;
  const response = await fetch(baseUrl + path, { ...options, headers: headers });

  if (!response.ok) {
    const serverMessage = await readServerMessage(response);
    throw new ApiError(response.status, `The API answered ${response.status} for ${path}`, serverMessage);
  }

  return (await response.json()) as ResponseBody;
}

// Error responses from our controllers look like {"message": "Room not found"} (see ApiExceptionHandler.java).
// Other errors, for example from a proxy, may have no body or one that isn't JSON.
async function readServerMessage(response: Response): Promise<string | null> {
  try {
    const body = (await response.json()) as { message?: unknown };
    if (typeof body.message === "string") {
      return body.message;
    }
  } catch {
    // Not JSON, so there is no message to show.
  }
  return null;
}
