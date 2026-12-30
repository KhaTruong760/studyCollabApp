"use client";

import { useState } from "react";
import { UserPlus } from "lucide-react";

import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
  DialogTrigger,
} from "@/components/ui/dialog";
import { FormError, SubmitButton } from "@/features/auth/form-controls";
import { getApiErrorMessage } from "@/lib/api/client";
import { createInvite, type CreatedInvite, type InviteRole } from "@/lib/api/rooms";

// The "Invite" button, shown only to the room's owner, and the dialog it opens.
// First the owner picks a role, then the dialog shows the new link.
export function InviteDialog({ roomId }: { roomId: string }) {
  const [isOpen, setIsOpen] = useState(false);

  return (
    <Dialog open={isOpen} onOpenChange={setIsOpen}>
      <DialogTrigger className="inline-flex h-11 items-center gap-2 rounded-xl bg-[#376E50] px-5 font-semibold text-white hover:bg-[#2E5D43]">
        <UserPlus className="size-5" aria-hidden="true" />
        Invite
      </DialogTrigger>
      <DialogContent className="p-6 sm:max-w-md">
        <DialogHeader>
          <DialogTitle className="text-xl font-semibold text-[#1F3A2E]">Invite people</DialogTitle>
          <DialogDescription>Create one link and send it to your whole group.</DialogDescription>
        </DialogHeader>
        {/* Closing the dialog removes this component, so it starts fresh next time. */}
        <InviteLinkCreator roomId={roomId} />
      </DialogContent>
    </Dialog>
  );
}

function InviteLinkCreator({ roomId }: { roomId: string }) {
  const [role, setRole] = useState<InviteRole>("EDITOR");
  const [invite, setInvite] = useState<CreatedInvite | null>(null);
  const [isBusy, setIsBusy] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  async function handleSubmit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setIsBusy(true);
    setErrorMessage(null);

    try {
      const newInvite = await createInvite(roomId, role);
      setInvite(newInvite);
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error));
    }

    setIsBusy(false);
  }

  if (invite !== null) {
    return <InviteLink invite={invite} />;
  }

  return (
    <form onSubmit={handleSubmit} className="flex flex-col gap-4">
      <fieldset className="flex flex-col gap-2">
        <legend className="mb-2 text-sm font-semibold text-[#1F3A2E]">People who join with this link</legend>
        <RoleOption
          label="Can edit"
          description="Draw, highlight and add to documents"
          isSelected={role === "EDITOR"}
          onSelect={() => setRole("EDITOR")}
        />
        <RoleOption
          label="Can view"
          description="Follow along without changing anything"
          isSelected={role === "VIEWER"}
          onSelect={() => setRole("VIEWER")}
        />
      </fieldset>
      <FormError message={errorMessage} />
      <SubmitButton isBusy={isBusy} label="Create link" busyLabel="Creating..." />
    </form>
  );
}

type RoleOptionProps = {
  label: string;
  description: string;
  isSelected: boolean;
  onSelect: () => void;
};

function RoleOption({ label, description, isSelected, onSelect }: RoleOptionProps) {
  return (
    <label className="flex cursor-pointer items-start gap-3 rounded-xl border border-[#E2DED3] p-3 has-checked:border-[#376E50] has-checked:bg-[#E3EDE0]">
      <input
        type="radio"
        name="invite-role"
        checked={isSelected}
        onChange={onSelect}
        className="mt-1 accent-[#376E50]"
      />
      <span className="flex flex-col">
        <span className="font-semibold text-[#1F3A2E]">{label}</span>
        <span className="text-[#6B6B6B]">{description}</span>
      </span>
    </label>
  );
}

function InviteLink({ invite }: { invite: CreatedInvite }) {
  const [copyMessage, setCopyMessage] = useState<string | null>(null);

  const link = `${window.location.origin}/invite/${invite.token}`;
  const expiryDate = new Date(invite.expiresAt).toLocaleDateString(undefined, { dateStyle: "medium" });

  async function handleCopy() {
    try {
      await navigator.clipboard.writeText(link);
      setCopyMessage("Copied!");
    } catch {
      // Browsers can refuse, for example when the page is not served over HTTPS.
      setCopyMessage("Couldn't copy. Select the link and copy it yourself.");
    }
  }

  return (
    <div className="flex flex-col gap-4">
      <div className="flex gap-2">
        <input
          readOnly
          aria-label="Invite link"
          value={link}
          onFocus={(event) => event.target.select()}
          className="h-11 min-w-0 flex-1 rounded-xl border border-[#E2DED3] px-3 text-[#1F3A2E]"
        />
        <button
          type="button"
          onClick={handleCopy}
          className="h-11 rounded-xl bg-[#376E50] px-5 font-semibold text-white hover:bg-[#2E5D43]"
        >
          Copy
        </button>
      </div>
      <p role="status" className="min-h-5 text-[#376E50]">
        {copyMessage}
      </p>
      <p className="text-[#6B6B6B]">
        Anyone with this link can join until {expiryDate}. Copy it now: for safety, we can&apos;t show it again.
      </p>
    </div>
  );
}
