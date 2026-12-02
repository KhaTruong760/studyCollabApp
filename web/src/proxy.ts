import { NextResponse } from "next/server";

// Runs before every matched request. Placeholder for now: it lets every request through.
// Later this is where signed-out users get redirected to /sign-in.
export function proxy() {
  return NextResponse.next();
}

export const config = {
  // Skip Next.js internals and static files.
  matcher: ["/((?!_next/static|_next/image|favicon.ico).*)"],
};
