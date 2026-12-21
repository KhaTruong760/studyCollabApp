import { RequireSession } from "@/features/auth/require-session";

// Layout for signed-in pages. Will hold the app header.
// RequireSession sends signed-out visitors to /sign-in.
export default function AppLayout({ children }: { children: React.ReactNode }) {
  return <RequireSession>{children}</RequireSession>;
}
