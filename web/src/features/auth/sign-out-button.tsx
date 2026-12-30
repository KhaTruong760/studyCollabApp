"use client";

import { useRouter } from "next/navigation";

import { Button } from "@/components/ui/button";
import { signOut } from "@/lib/auth/session";

export function SignOutButton() {
  const router = useRouter();

  function handleSignOut() {
    signOut();
    router.replace("/sign-in");
  }

  return (
    <Button variant="outline" onClick={handleSignOut}>
      Sign out
    </Button>
  );
}
