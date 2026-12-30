import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import { AcceptInvite } from "@/features/rooms/accept-invite";
import { ApiError } from "@/lib/api/client";
import * as currentUser from "@/lib/api/current-user";
import * as rooms from "@/lib/api/rooms";

const replaceMock = vi.fn();
vi.mock("next/navigation", () => ({
  useRouter: () => ({ replace: replaceMock }),
}));

const PREVIEW: rooms.InvitePreview = {
  roomName: "Biology Midterm",
  invitedByName: "Olivia",
  role: "EDITOR",
  memberNames: ["Olivia", "Eddie"],
  expiresAt: "2027-01-05T10:00:00Z",
};

beforeEach(() => {
  vi.spyOn(currentUser, "loadCurrentUser").mockResolvedValue({ userId: "user-1", handle: "nora", displayName: "Nora" });
});

afterEach(() => {
  cleanup();
  vi.restoreAllMocks();
  replaceMock.mockReset();
});

describe("AcceptInvite", () => {
  it("joins only after the button is clicked, then opens the room", async () => {
    vi.spyOn(rooms, "previewInvite").mockResolvedValue(PREVIEW);
    const acceptMock = vi
      .spyOn(rooms, "acceptInvite")
      .mockResolvedValue({ id: "room-1", name: "Biology Midterm", myRole: "EDITOR", members: [] });

    render(<AcceptInvite token="abc" />);
    const joinButton = await screen.findByRole("button", { name: "Join room" });
    expect(acceptMock).not.toHaveBeenCalled();
    fireEvent.click(joinButton);

    await waitFor(() => expect(replaceMock).toHaveBeenCalledWith("/rooms/room-1"));
    expect(acceptMock).toHaveBeenCalledWith("abc");
  });

  it("explains why a link doesn't work", async () => {
    const serverMessage = "This invite link has expired. Ask for a new one";
    vi.spyOn(rooms, "previewInvite").mockRejectedValue(new ApiError(410, "gone", serverMessage));

    render(<AcceptInvite token="abc" />);

    expect((await screen.findByRole("alert")).textContent).toBe(serverMessage);
    expect(screen.queryByRole("button", { name: "Join room" })).toBeNull();
  });

  it("lets people try again when the room is full", async () => {
    vi.spyOn(rooms, "previewInvite").mockResolvedValue(PREVIEW);
    vi.spyOn(rooms, "acceptInvite").mockRejectedValue(new ApiError(409, "conflict", "This room is full"));

    render(<AcceptInvite token="abc" />);
    fireEvent.click(await screen.findByRole("button", { name: "Join room" }));

    expect((await screen.findByRole("alert")).textContent).toBe("This room is full");
    expect(screen.getByRole("button", { name: "Join room" }).hasAttribute("disabled")).toBe(false);
  });
});
