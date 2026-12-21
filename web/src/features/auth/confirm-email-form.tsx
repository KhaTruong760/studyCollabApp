"use client";

import { useState } from "react";

import { confirmSignUp, resendConfirmationCode } from "@/lib/auth/cognito";
import { getAuthErrorMessage } from "@/features/auth/auth-error-message";
import { FormError, SubmitButton, TextField } from "@/features/auth/form-controls";

// The second step of sign-up: the user types the code Cognito emailed them.
// Also shown on the sign-in page when someone signs in before confirming their email.

type ConfirmEmailFormProps = {
  email: string;
  // Runs after Cognito accepts the code. The parent signs the user in from here.
  onConfirmed: () => Promise<void>;
};

export function ConfirmEmailForm({ email, onConfirmed }: ConfirmEmailFormProps) {
  const [code, setCode] = useState("");
  const [isBusy, setIsBusy] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  async function handleSubmit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setIsBusy(true);
    setErrorMessage(null);
    setNotice(null);

    try {
      await confirmSignUp(email, code.trim());
      await onConfirmed();
    } catch (error) {
      setErrorMessage(getAuthErrorMessage(error));
      setIsBusy(false);
    }
  }

  async function handleResend() {
    setErrorMessage(null);
    setNotice(null);

    try {
      await resendConfirmationCode(email);
      setNotice("We sent a new code. It can take a minute to arrive.");
    } catch (error) {
      setErrorMessage(getAuthErrorMessage(error));
    }
  }

  return (
    <form onSubmit={handleSubmit} className="flex flex-col gap-6">
      <div className="flex flex-col gap-2">
        <h2 className="text-4xl font-semibold text-[#1F3A2E]">Check your email.</h2>
        <p className="text-[#6B6B6B]">
          We sent a code to <span className="font-semibold text-[#1F3A2E]">{email}</span>. Type it below to finish.
        </p>
      </div>

      <TextField
        id="confirmation-code"
        label="Confirmation code"
        value={code}
        onChange={setCode}
        placeholder="123456"
        autoComplete="one-time-code"
      />

      <FormError message={errorMessage} />
      {notice !== null && <p className="text-sm text-[#376E50]">{notice}</p>}

      <SubmitButton isBusy={isBusy} label="Confirm and continue" busyLabel="Checking..." />

      <button type="button" onClick={handleResend} className="text-sm font-semibold text-[#376E50] hover:underline">
        Didn&apos;t get it? Send a new code
      </button>
    </form>
  );
}
