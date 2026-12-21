import { AuthPageShell } from "@/features/auth/auth-page-shell";
import { SignInForm } from "@/features/auth/sign-in-form";

export default function SignInPage() {
  return (
    <AuthPageShell
      headlineLines={["Pick up where", "you left off."]}
      switchPrompt="New around here?"
      switchLinkText="Sign up"
      switchLinkHref="/sign-up"
    >
      <SignInForm />
    </AuthPageShell>
  );
}
