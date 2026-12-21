"use client";

import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";

import { loadCurrentUser, type CurrentUser } from "@/lib/api/current-user";
import { getDisplayName, signOut } from "@/lib/auth/session";
import { Button } from "@/components/ui/button";

// Says hello to the signed-in user and offers a sign-out button.
//
// It also loads the user's profile from the API, which creates it on the first sign-in.
// That proves the whole chain works: Cognito issued the token, the browser sent it, and Spring accepted it.
// Until the profile arrives, we show the name from the ID token so the page doesn't flicker.

export function Greeting() {
  const router = useRouter();
  const [displayName] = useState(() => getDisplayName());
  const [currentUser, setCurrentUser] = useState<CurrentUser | null>(null);
  const [loadFailed, setLoadFailed] = useState(false);

  useEffect(() => {
    loadCurrentUser()
      .then((user) => setCurrentUser(user))
      .catch(() => setLoadFailed(true));
  }, []);

  function handleSignOut() {
    signOut();
    router.replace("/sign-in");
  }

  let greetingText = "Hi there!";
  if (currentUser !== null) {
    greetingText = `Hi, ${currentUser.displayName}!`;
  } else if (displayName !== null) {
    greetingText = `Hi, ${displayName}!`;
  }

  return (
    <div className="flex flex-col items-center gap-3">
      <h1 className="text-2xl font-semibold">{greetingText}</h1>
      {currentUser !== null && <p className="text-sm text-muted-foreground">@{currentUser.handle}</p>}
      {loadFailed && (
        <p className="text-sm text-destructive">The server didn&apos;t accept your sign-in. Try signing out and in again.</p>
      )}
      <Button variant="outline" onClick={handleSignOut}>
        Sign out
      </Button>
    </div>
  );
}
