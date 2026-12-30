"use client";

import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { ArrowRight } from "lucide-react";

import { FormError } from "@/features/auth/form-controls";
import { getApiErrorMessage } from "@/lib/api/client";
import { loadCurrentUser, type CurrentUser } from "@/lib/api/current-user";
import { acceptInvite, previewInvite, type InvitePreview } from "@/lib/api/rooms";
import { addNextPath } from "@/lib/auth/next-path";
import { signOut } from "@/lib/auth/session";

type InviteData = {
  user: CurrentUser;
  preview: InvitePreview;
};

// The card on the invite page: which room it is, who is in it, and the "Join room" button.
// Opening the page changes nothing; people only join when they click.
export function AcceptInvite({ token }: { token: string }) {
  const router = useRouter();
  const [inviteData, setInviteData] = useState<InviteData | null>(null);
  const [loadErrorMessage, setLoadErrorMessage] = useState<string | null>(null);
  const [joinErrorMessage, setJoinErrorMessage] = useState<string | null>(null);
  const [isJoining, setIsJoining] = useState(false);

  useEffect(() => {
    loadInviteData(token)
      .then((data) => setInviteData(data))
      .catch((error) => setLoadErrorMessage(getApiErrorMessage(error)));
  }, [token]);

  async function handleJoin() {
    setIsJoining(true);
    setJoinErrorMessage(null);

    try {
      const room = await acceptInvite(token);
      // Keep the button disabled while the room page loads. "replace" keeps the
      // invite out of the browser history, so Back doesn't lead here again.
      router.replace(`/rooms/${room.id}`);
    } catch (error) {
      setJoinErrorMessage(getApiErrorMessage(error));
      setIsJoining(false);
    }
  }

  function handleSwitchAccount() {
    signOut();
    router.replace(addNextPath("/sign-in", `/invite/${token}`));
  }

  if (loadErrorMessage !== null) {
    return (
      <div className="flex flex-col gap-4">
        <h1 className="text-3xl font-semibold text-[#1F3A2E]">We couldn&apos;t open this invite</h1>
        <FormError message={loadErrorMessage} />
      </div>
    );
  }
  if (inviteData === null) {
    return <p className="text-[#6B6B6B]">Opening your invite…</p>;
  }

  const { user, preview } = inviteData;
  let roleDescription = "You'll be able to draw and add to documents.";
  if (preview.role === "VIEWER") {
    roleDescription = "You'll be able to follow along, but not make changes.";
  }

  return (
    <div className="flex flex-col gap-6">
      <span className="self-start rounded-md bg-[#E3EDE0] px-3 py-1.5 text-xs font-semibold text-[#376E50] uppercase">
        You&apos;re invited
      </span>
      <h1 className="text-4xl font-semibold break-words text-[#1F3A2E]">{preview.roomName}</h1>

      <div className="border-t border-[#E2DED3] pt-6">
        <p className="font-semibold text-[#1F3A2E]">{preview.invitedByName} invited you</p>
        <p className="text-[#6B6B6B]">{roleDescription}</p>
      </div>

      <div className="flex flex-col gap-2">
        <h2 className="text-xs font-semibold text-[#6B6B6B] uppercase">
          Meet your study circle ({preview.memberNames.length})
        </h2>
        <ul className="flex flex-wrap gap-2">
          {preview.memberNames.map((memberName, index) => (
            // Two members can have the same name, so the name alone is not a unique key.
            <li key={`${index}-${memberName}`} className="rounded-full bg-[#FAF8F3] px-3 py-1 text-sm text-[#1F3A2E]">
              {memberName}
            </li>
          ))}
        </ul>
      </div>

      <FormError message={joinErrorMessage} />

      <button
        type="button"
        onClick={handleJoin}
        disabled={isJoining}
        className="flex h-12 w-full items-center justify-center gap-2 rounded-xl bg-[#376E50] font-semibold text-white hover:bg-[#2E5D43] disabled:opacity-60"
      >
        {isJoining ? "Joining..." : "Join room"}
        <ArrowRight className="size-5" aria-hidden="true" />
      </button>

      <div className="flex flex-wrap justify-between gap-2 text-sm">
        <span className="text-[#6B6B6B]">Joining as {user.displayName}</span>
        <button type="button" onClick={handleSwitchAccount} className="font-semibold text-[#376E50] hover:underline">
          Not you? Switch account
        </button>
      </div>
    </div>
  );
}

// Loads the user first because someone who just signed up has no profile yet, and joining needs one.
async function loadInviteData(token: string): Promise<InviteData> {
  const user = await loadCurrentUser();
  const preview = await previewInvite(token);
  return { user: user, preview: preview };
}
