import { AppHeader } from "@/components/layout/app-header";
import { SignOutButton } from "@/features/auth/sign-out-button";
import { HomeDashboard } from "@/features/home/home-dashboard";

// /
export default function HomePage() {
  return (
    <div className="flex flex-1 flex-col bg-[#FAF8F3]">
      <AppHeader>
        <SignOutButton />
      </AppHeader>
      <main className="mx-auto w-full max-w-5xl flex-1 px-6 py-10">
        <HomeDashboard />
      </main>
    </div>
  );
}
