import { Suspense } from "react";
import { Lock } from "lucide-react";

import { AppHeader } from "@/components/layout/app-header";
import { RequireSession } from "@/features/auth/require-session";
import { AcceptInvite } from "@/features/rooms/accept-invite";

// /invite/:token (see design/[token].png)
// Signed-out visitors go to /sign-in first, and come back here afterwards.
export default function InvitePage({ params }: PageProps<"/invite/[token]">) {
  return (
    <div className="flex flex-1 flex-col bg-[#FAF8F3]">
      <AppHeader />
      <main className="mx-auto grid w-full max-w-6xl flex-1 items-start gap-8 px-6 py-10 md:grid-cols-2">
        <aside className="flex flex-col gap-4 rounded-3xl bg-[#F8EDC0] p-10 text-[#1F3A2E]">
          <p className="text-sm font-semibold text-[#376E50] uppercase">Good company. Great ideas.</p>
          <p className="text-5xl leading-tight font-semibold">There&apos;s a seat for you here.</p>
          <p className="text-lg text-[#376E50]">
            Your people, your notes, your next &ldquo;aha!&rdquo; Learning feels better when you do it together.
          </p>
        </aside>

        <div className="flex flex-col gap-4">
          <div className="rounded-3xl border border-[#E2DED3] bg-white p-8">
            {/* The URL params are only known when a request arrives, so Next.js needs a <Suspense> fallback. */}
            <Suspense fallback={<p className="text-[#6B6B6B]">Opening your invite…</p>}>
              {params.then((resolvedParams) => (
                <RequireSession>
                  <AcceptInvite token={resolvedParams.token} />
                </RequireSession>
              ))}
            </Suspense>
          </div>
          <p className="flex items-center justify-center gap-2 text-sm text-[#6B6B6B]">
            <Lock className="size-4 text-[#376E50]" aria-hidden="true" />
            A private space. Only people with an invite can join.
          </p>
        </div>
      </main>
    </div>
  );
}
