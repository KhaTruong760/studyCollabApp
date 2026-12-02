// Layout for signed-in pages. Will hold the app header.
// For now it only renders its children, so the route builds.
export default function AppLayout({ children }: { children: React.ReactNode }) {
  return <>{children}</>;
}
