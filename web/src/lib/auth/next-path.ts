// Remembers where someone was going when we had to send them to /sign-in.
//
// Example: a signed-out visitor opens /invite/abc. We send them to /sign-in?next=%2Finvite%2Fabc,
// and after signing in (or signing up) they land on /invite/abc again.

const HOME_PATH = "/";

// Adds "?next=..." to /sign-in or /sign-up.
export function addNextPath(authPath: string, nextPath: string): string {
  if (nextPath === HOME_PATH) {
    // Home is where people go by default, so keep the URL short.
    return authPath;
  }
  const queryParameters = new URLSearchParams({ next: nextPath });
  return `${authPath}?${queryParameters.toString()}`;
}

// Reads "next" from a query string such as "?next=%2Finvite%2Fabc".
//
// Anyone can write a link to our sign-in page, so "next" can't be trusted. Only paths on our own
// site are accepted; otherwise a link could send people to a fake site right after they sign in.
export function readNextPath(queryString: string): string {
  const requestedPath = new URLSearchParams(queryString).get("next");
  if (requestedPath === null || !requestedPath.startsWith("/")) {
    return HOME_PATH;
  }

  // Let the browser's own URL rules decide where the path leads. "//evil.com" starts with "/",
  // but it points at another site.
  const ownOrigin = window.location.origin;
  let url: URL;
  try {
    url = new URL(requestedPath, ownOrigin);
  } catch {
    return HOME_PATH;
  }
  if (url.origin !== ownOrigin) {
    return HOME_PATH;
  }
  return url.pathname + url.search;
}
