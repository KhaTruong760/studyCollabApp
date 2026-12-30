import { RoomCard } from "@/features/rooms/room-card";
import type { RoomSummary } from "@/lib/api/rooms";

export function RoomGrid({ rooms }: { rooms: RoomSummary[] }) {
  if (rooms.length === 0) {
    return (
      <div className="rounded-2xl border border-dashed border-[#C9C4B5] p-10 text-center">
        <p className="font-semibold text-[#1F3A2E]">No rooms yet</p>
        <p className="mt-1 text-[#6B6B6B]">Create one, or ask a classmate for an invite link.</p>
      </div>
    );
  }

  return (
    <ul className="grid gap-5 sm:grid-cols-2">
      {rooms.map((room) => (
        <li key={room.id}>
          <RoomCard room={room} />
        </li>
      ))}
    </ul>
  );
}
