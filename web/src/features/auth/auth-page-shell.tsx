import { Suspense } from "react";
import { BookOpen } from "lucide-react";

import { AuthSwitchLink } from "@/features/auth/auth-switch-link";

// The two-column frame shared by the sign-in and sign-up pages (see design/sign-in.png).
// Left: the brand panel with a headline. Right: a link to the other page and the form.
//
// The colors come from the design mockups. They are written here directly because
// the rest of the app still uses the default shadcn theme.

type AuthPageShellProps = {
  // The large headline on the left panel, one string per line.
  headlineLines: string[];
  // The question and link in the top-right corner, e.g. "New around here?" + "Sign up".
  switchPrompt: string;
  switchLinkText: string;
  switchLinkHref: string;
  children: React.ReactNode;
};

export function AuthPageShell({
  headlineLines,
  switchPrompt,
  switchLinkText,
  switchLinkHref,
  children,
}: AuthPageShellProps) {
  return (
    <div className="flex min-h-screen flex-1 flex-col md:flex-row">
      <aside className="flex flex-col justify-between gap-10 bg-[#F8EDC0] p-8 text-[#1F3A2E] md:w-[46%] md:p-14">
        <div className="flex items-center gap-3">
          <BookOpen className="size-8 text-[#376E50]" aria-hidden="true" />
          <span className="text-3xl font-semibold">studybud</span>
        </div>

        <div className="flex flex-col gap-4">
          <p className="text-sm font-semibold tracking-wide text-[#376E50] uppercase">
            Good company. Great ideas.
          </p>
          <h1 className="text-4xl leading-tight font-semibold md:text-6xl">
            {headlineLines.map((line) => (
              <span key={line} className="block">
                {line}
              </span>
            ))}
          </h1>
          <p className="text-lg">A little focus. A few friends. A lot of possibilities.</p>
        </div>

        <p className="text-[#376E50]">A shared space for notes, friends &amp; fresh perspectives.</p>
      </aside>

      <main className="flex flex-1 flex-col bg-[#FAF8F3] p-8 md:p-14">
        <div className="flex justify-end gap-6 text-sm">
          <span className="text-[#6B6B6B]">{switchPrompt}</span>
          {/* The link reads the query string, which is only known in the browser, so it needs <Suspense>. */}
          <Suspense fallback={null}>
            <AuthSwitchLink text={switchLinkText} href={switchLinkHref} />
          </Suspense>
        </div>

        <div className="flex flex-1 items-center justify-center py-10">
          <div className="w-full max-w-md">{children}</div>
        </div>
      </main>
    </div>
  );
}
