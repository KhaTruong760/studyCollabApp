import { getAccessToken } from "@/lib/auth/session";

// A small wrapper around fetch for calling the Spring API.
// It adds the signed-in user's access token, so every request is authenticated.

const DEFAULT_API_URL = "http://localhost:8080";

// Thrown when the API answers with an error status. "status" is the HTTP status code.
export class ApiError extends Error {
  status: number;

  constructor(status: number, message: string) {
    super(message);
    this.name = "ApiError";
    this.status = status;
  }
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
    throw new ApiError(response.status, `The API answered ${response.status} for ${path}`);
  }

  return (await response.json()) as ResponseBody;
}
