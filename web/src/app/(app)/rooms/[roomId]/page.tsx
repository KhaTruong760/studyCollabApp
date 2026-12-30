import { Suspense } from "react";

import { AppHeader } from "@/components/layout/app-header";
import { RoomOverview } from "@/features/rooms/room-overview";

// /rooms/:roomId
export default function RoomPage({ params }: PageProps<"/rooms/[roomId]">) {
  return (
    <div className="flex flex-1 flex-col bg-[#FAF8F3]">
      <AppHeader />
      <main className="mx-auto w-full max-w-3xl flex-1 px-6 py-10">
        {/* The URL params are only known when a request arrives, so Next.js needs a <Suspense> fallback. */}
        <Suspense fallback={<p className="text-[#6B6B6B]">Loading the room…</p>}>
          {params.then((resolvedParams) => (
            <RoomOverview roomId={resolvedParams.roomId} />
          ))}
        </Suspense>
      </main>
    </div>
  );
}
