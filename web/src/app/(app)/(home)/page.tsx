import { Greeting } from "@/features/home/greeting";

// Placeholder page so the route builds. Replace with the real screen.
export default function HomePage() {
  return (
    <main className="flex flex-1 flex-col items-center justify-center gap-2 p-8">
      <Greeting />
      <p className="text-muted-foreground">Rooms, friends and tasks will show up here.</p>
    </main>
  );
}
