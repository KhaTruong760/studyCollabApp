"use client";

import { useState } from "react";
import { useRouter } from "next/navigation";
import { Plus } from "lucide-react";

import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
  DialogTrigger,
} from "@/components/ui/dialog";
import { FormError, SubmitButton, TextField } from "@/features/auth/form-controls";
import { getApiErrorMessage } from "@/lib/api/client";
import { createRoom } from "@/lib/api/rooms";

// The "New room" button and the form it opens. After creating the room, we go straight to it.
export function CreateRoomDialog() {
  const router = useRouter();
  const [name, setName] = useState("");
  const [isBusy, setIsBusy] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  async function handleSubmit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setIsBusy(true);
    setErrorMessage(null);

    try {
      const room = await createRoom(name);
      // Keep the button disabled while the room page loads.
      router.push(`/rooms/${room.id}`);
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error));
      setIsBusy(false);
    }
  }

  return (
    <Dialog>
      <DialogTrigger className="inline-flex h-11 items-center gap-2 rounded-xl bg-[#376E50] px-5 font-semibold text-white hover:bg-[#2E5D43]">
        <Plus className="size-5" aria-hidden="true" />
        New room
      </DialogTrigger>
      <DialogContent className="p-6 sm:max-w-md">
        <DialogHeader>
          <DialogTitle className="text-xl font-semibold text-[#1F3A2E]">New study room</DialogTitle>
          <DialogDescription>A fresh space for your next big idea. Only people you invite can see it.</DialogDescription>
        </DialogHeader>
        <form onSubmit={handleSubmit} className="flex flex-col gap-4">
          <TextField
            id="room-name"
            label="Room name"
            value={name}
            onChange={setName}
            placeholder="Biology Midterm"
            autoComplete="off"
          />
          <FormError message={errorMessage} />
          <SubmitButton isBusy={isBusy} label="Create room" busyLabel="Creating..." />
        </form>
      </DialogContent>
    </Dialog>
  );
}
