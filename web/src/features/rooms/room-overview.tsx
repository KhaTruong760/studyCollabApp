"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { ArrowLeft, FileText } from "lucide-react";

import { FormError } from "@/features/auth/form-controls";
import { InviteDialog } from "@/features/rooms/invite-dialog";
import { ROLE_LABELS } from "@/features/rooms/role-labels";
import { getApiErrorMessage } from "@/lib/api/client";
import { loadCurrentUser } from "@/lib/api/current-user";
import { getRoom, type RoomDetails, type RoomMember } from "@/lib/api/rooms";

// Uploads arrive in week 4. Until then every room has one document, which shows the sample PDF.
const SAMPLE_DOCUMENT_ID = "sample";

// The room's front page: its name, who is in it, the invite button and the documents.
export function RoomOverview({ roomId }: { roomId: string }) {
  const [room, setRoom] = useState<RoomDetails | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  useEffect(() => {
    loadRoom(roomId)
      .then((loadedRoom) => setRoom(loadedRoom))
      .catch((error) => setErrorMessage(getApiErrorMessage(error)));
  }, [roomId]);

  return (
    <div className="flex flex-col gap-8">
      <Link href="/" className="flex items-center gap-1 text-sm font-semibold text-[#376E50] hover:underline">
        <ArrowLeft className="size-4" aria-hidden="true" />
        All rooms
      </Link>

      <FormError message={errorMessage} />
      {room === null && errorMessage === null && <p className="text-[#6B6B6B]">Loading the room…</p>}
      {room !== null && <LoadedRoom room={room} />}
    </div>
  );
}

function LoadedRoom({ room }: { room: RoomDetails }) {
  return (
    <>
      <div className="flex items-center justify-between gap-4">
        <h1 className="min-w-0 text-4xl font-semibold break-words text-[#1F3A2E]">{room.name}</h1>
        {/* The server only lets the owner create links, so nobody else sees the button. */}
        {room.myRole === "OWNER" && <InviteDialog roomId={room.id} />}
      </div>

      <section className="flex flex-col gap-3">
        <h2 className="text-lg font-semibold text-[#1F3A2E]">Documents</h2>
        <Link
          href={`/rooms/${room.id}/documents/${SAMPLE_DOCUMENT_ID}`}
          className="flex items-center gap-3 rounded-2xl border border-[#E2DED3] bg-white p-5 font-semibold text-[#1F3A2E] hover:border-[#376E50]"
        >
          <FileText className="size-5 text-[#376E50]" aria-hidden="true" />
          Sample document
        </Link>
      </section>

      <section className="flex flex-col gap-3">
        <h2 className="text-lg font-semibold text-[#1F3A2E]">Members ({room.members.length})</h2>
        <ul className="divide-y divide-[#E2DED3] rounded-2xl border border-[#E2DED3] bg-white">
          {room.members.map((member) => (
            <MemberRow key={member.userId} member={member} />
          ))}
        </ul>
      </section>
    </>
  );
}

function MemberRow({ member }: { member: RoomMember }) {
  return (
    <li className="flex items-center justify-between gap-4 px-5 py-3">
      <span>
        <span className="font-semibold text-[#1F3A2E]">{member.displayName}</span>{" "}
        <span className="text-sm text-[#6B6B6B]">@{member.handle}</span>
      </span>
      <span className="text-sm text-[#6B6B6B]">{ROLE_LABELS[member.role]}</span>
    </li>
  );
}

// Loads the user first because that creates their profile if this is the first page they ever open.
async function loadRoom(roomId: string): Promise<RoomDetails> {
  await loadCurrentUser();
  return await getRoom(roomId);
}
