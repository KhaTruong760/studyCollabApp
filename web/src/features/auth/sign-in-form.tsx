"use client";

import { useState } from "react";
import { useRouter } from "next/navigation";

import { CognitoError, resendConfirmationCode, signIn } from "@/lib/auth/cognito";
import { readNextPath } from "@/lib/auth/next-path";
import { saveSession } from "@/lib/auth/session";
import { getAuthErrorMessage } from "@/features/auth/auth-error-message";
import { ConfirmEmailForm } from "@/features/auth/confirm-email-form";
import { FormError, PasswordField, SubmitButton, TextField } from "@/features/auth/form-controls";

// Signs the user in with email and password, saves the tokens and goes to the page
// they were trying to open (see next-path.ts), or the home page.
//
// If the user signed up but never confirmed their email, Cognito refuses the sign-in.
// In that case we send a fresh code and show the confirm step right here.

export function SignInForm() {
  const router = useRouter();

  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [isBusy, setIsBusy] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [needsEmailConfirmation, setNeedsEmailConfirmation] = useState(false);

  async function signInAndContinue() {
    const tokens = await signIn(email.trim(), password);
    saveSession(tokens);
    router.push(readNextPath(window.location.search));
  }

  async function handleSubmit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setIsBusy(true);
    setErrorMessage(null);

    try {
      await signInAndContinue();
      // Keep the button disabled while the next page loads.
      return;
    } catch (error) {
      const isUnconfirmed = error instanceof CognitoError && error.code === "UserNotConfirmedException";
      if (isUnconfirmed) {
        await startEmailConfirmation();
      } else {
        setErrorMessage(getAuthErrorMessage(error));
      }
    }

    setIsBusy(false);
  }

  async function startEmailConfirmation() {
    try {
      await resendConfirmationCode(email.trim());
      setNeedsEmailConfirmation(true);
    } catch (error) {
      setErrorMessage(getAuthErrorMessage(error));
    }
  }

  if (needsEmailConfirmation) {
    return <ConfirmEmailForm email={email.trim()} onConfirmed={signInAndContinue} />;
  }

  return (
    <form onSubmit={handleSubmit} className="flex flex-col gap-6">
      <div className="flex flex-col gap-2">
        <h2 className="text-4xl font-semibold text-[#1F3A2E]">Hey, welcome back!</h2>
        <p className="text-[#6B6B6B]">Your notes and your people are right here.</p>
      </div>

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
        placeholder="Enter your password"
        autoComplete="current-password"
      />

      <FormError message={errorMessage} />

      <SubmitButton isBusy={isBusy} label="Sign in" busyLabel="Signing in..." />

      <p className="text-sm text-[#6B6B6B]">A good study session is just one click away.</p>
    </form>
  );
}
