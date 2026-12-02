// Layout for a room. Will hold the room top bar and document sidebar.
// For now it only renders its children, so the route builds.
export default function RoomLayout({ children }: { children: React.ReactNode }) {
  return <>{children}</>;
}
