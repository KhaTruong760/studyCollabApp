"use client";

import { useEffect, useSyncExternalStore } from "react";
import { useRouter } from "next/navigation";

import { isSignedIn } from "@/lib/auth/session";

// Shows its children only to signed-in users. Everyone else is sent to /sign-in.
//
// The tokens live in localStorage, which only exists in the browser. useSyncExternalStore lets us
// read it safely: during server rendering it uses the server value (false, so nothing is shown),
// and in the browser it reads the real value.
//
// This only hides pages. The real protection is the Spring API, which rejects requests without a valid token.

export function RequireSession({ children }: { children: React.ReactNode }) {
  const router = useRouter();
  const signedIn = useSyncExternalStore(subscribeToNothing, isSignedIn, getServerValue);

  useEffect(() => {
    if (!signedIn) {
      router.replace("/sign-in");
    }
  }, [signedIn, router]);

  if (!signedIn) {
    return null;
  }

  return <>{children}</>;
}

// We don't need to be told about changes: signing in or out always navigates to a new page.
function subscribeToNothing() {
  return () => {};
}

function getServerValue() {
  return false;
}
