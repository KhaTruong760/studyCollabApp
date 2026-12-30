"use client";

import { useState } from "react";
import { useRouter } from "next/navigation";

import { signIn, signUp } from "@/lib/auth/cognito";
import { readNextPath } from "@/lib/auth/next-path";
import { saveSession } from "@/lib/auth/session";
import { getAuthErrorMessage } from "@/features/auth/auth-error-message";
import { ConfirmEmailForm } from "@/features/auth/confirm-email-form";
import { FormError, PasswordField, SubmitButton, TextField } from "@/features/auth/form-controls";

// Sign-up happens in two steps:
//   1. "details": the user enters a display name, email and password, and Cognito creates the account.
//   2. "confirm": the user types the code Cognito emailed them. Then we sign them in and go to
//      the page they were trying to open (see next-path.ts), or the home page.

type Step = "details" | "confirm";

export function SignUpForm() {
  const router = useRouter();

  const [step, setStep] = useState<Step>("details");
  const [displayName, setDisplayName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [isBusy, setIsBusy] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  async function handleSubmit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setIsBusy(true);
    setErrorMessage(null);

    try {
      await signUp(email.trim(), password, displayName.trim());
      setStep("confirm");
    } catch (error) {
      setErrorMessage(getAuthErrorMessage(error));
    }

    setIsBusy(false);
  }

  // After the email is confirmed we still have the password in memory, so we can sign in
  // right away instead of asking the user to type it again.
  async function signInAfterConfirming() {
    const tokens = await signIn(email.trim(), password);
    saveSession(tokens);
    router.push(readNextPath(window.location.search));
  }

  if (step === "confirm") {
    return <ConfirmEmailForm email={email.trim()} onConfirmed={signInAfterConfirming} />;
  }

  return (
    <form onSubmit={handleSubmit} className="flex flex-col gap-6">
      <div className="flex flex-col gap-2">
        <h2 className="text-4xl font-semibold text-[#1F3A2E]">Find your study people.</h2>
        <p className="text-[#6B6B6B]">Make room for your next big idea. It&apos;s free.</p>
      </div>

      <TextField
        id="display-name"
        label="Display name"
        value={displayName}
        onChange={setDisplayName}
        placeholder="What should we call you?"
        autoComplete="name"
      />
      <TextField
        id="email"
        label="Email address"
        type="email"
        value={email}
        onChange={setEmail}
        placeholder="you@university.edu"
        autoComplete="email"
      />
      <PasswordField
        id="password"
        label="Password"
        value={password}
        onChange={setPassword}
        placeholder="Create a password"
        autoComplete="new-password"
        hint="At least 8 characters. Make it a good one."
      />

      <FormError message={errorMessage} />

      <SubmitButton isBusy={isBusy} label="Create your account" busyLabel="Creating your account..." />

      <p className="text-sm text-[#6B6B6B]">
        By joining, you agree to our Terms of Service and Privacy Policy. Let&apos;s keep this a kind space.
      </p>
    </form>
  );
}
