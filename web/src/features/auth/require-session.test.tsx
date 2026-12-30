import { act } from "react";
import { hydrateRoot, type Root } from "react-dom/client";
import { renderToString } from "react-dom/server";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import { RequireSession } from "@/features/auth/require-session";
import * as session from "@/lib/auth/session";

const replaceMock = vi.fn();
const router = { replace: replaceMock };
vi.mock("next/navigation", () => ({
  useRouter: () => router,
}));

const page = (
  <RequireSession>
    <p>Secret page</p>
  </RequireSession>
);

let root: Root;
let container: HTMLDivElement;

// Loads the page the way a browser refresh does: the server renders it first, then React takes over.
async function loadPage() {
  container = document.createElement("div");
  container.innerHTML = renderToString(page);
  await act(async () => {
    root = hydrateRoot(container, page);
  });
}

beforeEach(() => {
  // Tells React that this is a test, so act() works.
  vi.stubGlobal("IS_REACT_ACT_ENVIRONMENT", true);
});

afterEach(async () => {
  await act(async () => root.unmount());
  vi.restoreAllMocks();
  vi.unstubAllGlobals();
  replaceMock.mockReset();
  window.history.replaceState(null, "", "/");
});

describe("RequireSession", () => {
  it("keeps signed-in users on the page after a refresh", async () => {
    vi.spyOn(session, "isSignedIn").mockReturnValue(true);

    await loadPage();

    expect(replaceMock).not.toHaveBeenCalled();
    expect(container.textContent).toBe("Secret page");
  });

  it("sends signed-out visitors to sign in and remembers the page", async () => {
    vi.spyOn(session, "isSignedIn").mockReturnValue(false);
    window.history.replaceState(null, "", "/invite/abc");

    await loadPage();

    expect(replaceMock).toHaveBeenCalledWith("/sign-in?next=%2Finvite%2Fabc");
    expect(container.textContent).toBe("");
  });
});
