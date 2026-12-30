"use client";

import { useEffect, useState } from "react";

import { FormError } from "@/features/auth/form-controls";
import { Greeting } from "@/features/home/greeting";
import { CreateRoomDialog } from "@/features/rooms/create-room-dialog";
import { RoomGrid } from "@/features/rooms/room-grid";
import { getApiErrorMessage } from "@/lib/api/client";
import { loadCurrentUser, type CurrentUser } from "@/lib/api/current-user";
import { listMyRooms, type RoomSummary } from "@/lib/api/rooms";

type HomeData = {
  user: CurrentUser;
  rooms: RoomSummary[];
};

// Everything on the home page. Friends and tasks are added in week 7.
export function HomeDashboard() {
  const [homeData, setHomeData] = useState<HomeData | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  useEffect(() => {
    loadHomeData()
      .then((data) => setHomeData(data))
      .catch((error) => setErrorMessage(getApiErrorMessage(error)));
  }, []);

  if (errorMessage !== null) {
    return <FormError message={errorMessage} />;
  }
  if (homeData === null) {
    return <p className="text-[#6B6B6B]">Loading your rooms…</p>;
  }

  return (
    <div className="flex flex-col gap-10">
      <Greeting displayName={homeData.user.displayName} />

      <section className="flex flex-col gap-6">
        <div className="flex items-center justify-between gap-4">
          <h2 className="text-2xl font-semibold text-[#1F3A2E]">Your rooms</h2>
          <CreateRoomDialog />
        </div>
        <RoomGrid rooms={homeData.rooms} />
      </section>
    </div>
  );
}

// The user must be loaded first, not at the same time: on someone's first visit that call creates
// their profile, and the rooms endpoint refuses people who don't have one yet.
async function loadHomeData(): Promise<HomeData> {
  const user = await loadCurrentUser();
  const rooms = await listMyRooms();
  return { user: user, rooms: rooms };
}
