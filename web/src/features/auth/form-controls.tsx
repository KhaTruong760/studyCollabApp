"use client";

import { useState } from "react";
import { Eye, EyeOff } from "lucide-react";

// Small form pieces shared by the sign-in, sign-up and confirm-email forms.

const INPUT_CLASS_NAME =
  "h-12 w-full rounded-xl border border-[#E2DED3] bg-white px-4 text-base text-[#1F3A2E] outline-none " +
  "placeholder:text-[#8A8A8A] focus:border-[#376E50] focus:ring-2 focus:ring-[#376E50]/20";

type TextFieldProps = {
  id: string;
  label: string;
  type?: "text" | "email";
  value: string;
  onChange: (value: string) => void;
  placeholder?: string;
  autoComplete?: string;
};

export function TextField({ id, label, type = "text", value, onChange, placeholder, autoComplete }: TextFieldProps) {
  return (
    <div className="flex flex-col gap-2">
      <label htmlFor={id} className="text-sm font-semibold text-[#1F3A2E]">
        {label}
      </label>
      <input
        id={id}
        type={type}
        required
        value={value}
        onChange={(event) => onChange(event.target.value)}
        placeholder={placeholder}
        autoComplete={autoComplete}
        className={INPUT_CLASS_NAME}
      />
    </div>
  );
}

type PasswordFieldProps = {
  id: string;
  label: string;
  value: string;
  onChange: (value: string) => void;
  placeholder: string;
  autoComplete: "current-password" | "new-password";
  hint?: string;
};

// A password input with an eye button that shows or hides what was typed.
export function PasswordField({ id, label, value, onChange, placeholder, autoComplete, hint }: PasswordFieldProps) {
  const [isVisible, setIsVisible] = useState(false);

  let inputType = "password";
  if (isVisible) {
    inputType = "text";
  }

  let toggleLabel = "Show password";
  if (isVisible) {
    toggleLabel = "Hide password";
  }

  return (
    <div className="flex flex-col gap-2">
      <label htmlFor={id} className="text-sm font-semibold text-[#1F3A2E]">
        {label}
      </label>
      <div className="relative">
        <input
          id={id}
          type={inputType}
          required
          value={value}
          onChange={(event) => onChange(event.target.value)}
          placeholder={placeholder}
          autoComplete={autoComplete}
          className={INPUT_CLASS_NAME + " pr-12"}
        />
        <button
          type="button"
          onClick={() => setIsVisible(!isVisible)}
          aria-label={toggleLabel}
          className="absolute top-1/2 right-3 -translate-y-1/2 rounded-md p-1 text-[#4A4A4A] hover:bg-black/5"
        >
          {isVisible ? <EyeOff className="size-5" /> : <Eye className="size-5" />}
        </button>
      </div>
      {hint !== undefined && <p className="text-xs text-[#6B6B6B]">{hint}</p>}
    </div>
  );
}

type SubmitButtonProps = {
  isBusy: boolean;
  label: string;
  busyLabel: string;
};

export function SubmitButton({ isBusy, label, busyLabel }: SubmitButtonProps) {
  return (
    <button
      type="submit"
      disabled={isBusy}
      className="h-12 w-full rounded-xl bg-[#376E50] text-base font-semibold text-white hover:bg-[#2E5D43] disabled:opacity-60"
    >
      {isBusy ? busyLabel : label}
    </button>
  );
}

export function FormError({ message }: { message: string | null }) {
  if (message === null) {
    return null;
  }

  return (
    <p role="alert" className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">
      {message}
    </p>
  );
}
