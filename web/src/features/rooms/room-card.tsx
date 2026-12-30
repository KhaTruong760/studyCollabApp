import Link from "next/link";
import { BookOpen } from "lucide-react";

import { ROLE_LABELS } from "@/features/rooms/role-labels";
import type { RoomSummary } from "@/lib/api/rooms";

// One room on the home page. Clicking it opens the room.
// Members, last activity and "tasks for you" are added in week 7.
export function RoomCard({ room }: { room: RoomSummary }) {
  return (
    <Link
      href={`/rooms/${room.id}`}
      className="flex flex-col gap-4 rounded-2xl border border-[#E2DED3] bg-white p-6 hover:border-[#376E50]"
    >
      <div className="flex items-center gap-3">
        <span className="rounded-xl bg-[#E3EDE0] p-3">
          <BookOpen className="size-5 text-[#376E50]" aria-hidden="true" />
        </span>
        <span className="rounded-md bg-[#E3EDE0] px-2.5 py-1 text-xs font-semibold text-[#1F3A2E]">
          {ROLE_LABELS[room.myRole]}
        </span>
      </div>
      <h3 className="text-xl font-semibold break-words text-[#1F3A2E]">{room.name}</h3>
    </Link>
  );
}
