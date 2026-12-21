import { AuthPageShell } from "@/features/auth/auth-page-shell";
import { SignUpForm } from "@/features/auth/sign-up-form";

export default function SignUpPage() {
  return (
    <AuthPageShell
      headlineLines={["Big ideas start", "with your people."]}
      switchPrompt="Already part of the club?"
      switchLinkText="Sign in"
      switchLinkHref="/sign-in"
    >
      <SignUpForm />
    </AuthPageShell>
  );
}
