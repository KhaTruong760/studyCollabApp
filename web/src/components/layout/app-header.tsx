import Link from "next/link";
import { BookOpen } from "lucide-react";

// The bar at the top of a page: the logo on the left, and whatever the page needs on the right.
// Classmate search and the user menu are added in week 7.
export function AppHeader({ children }: { children?: React.ReactNode }) {
  return (
    <header className="flex items-center justify-between gap-4 border-b border-[#E2DED3] bg-white px-6 py-4 md:px-12">
      <Link href="/" className="flex items-center gap-2 text-[#1F3A2E]">
        <BookOpen className="size-7 text-[#376E50]" aria-hidden="true" />
        <span className="text-2xl font-semibold">studybud</span>
      </Link>
      {children}
    </header>
  );
}
