import { NextResponse } from "next/server";

// Runs before every matched request. Placeholder for now: it lets every request through.
// Signed-out users are redirected to /sign-in by RequireSession in the browser instead,
// because the session tokens live in localStorage, which this server-side code cannot read.
export function proxy() {
  return NextResponse.next();
}

export const config = {
  // Skip Next.js internals and static files.
  matcher: ["/((?!_next/static|_next/image|favicon.ico).*)"],
};
