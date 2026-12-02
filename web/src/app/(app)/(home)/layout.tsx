// Layout for the home page. Will hold the tasks and friends sidebars.
// For now it only renders its children, so the route builds.
export default function HomeLayout({ children }: { children: React.ReactNode }) {
  return <>{children}</>;
}
