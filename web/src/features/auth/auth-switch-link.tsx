"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { ArrowRight } from "lucide-react";

// The link between the sign-in and sign-up pages. It carries "?next=..." along, so someone who
// opened an invite and still needs an account gets back to the invite after signing up.

type AuthSwitchLinkProps = {
  text: string;
  href: string;
};

export function AuthSwitchLink({ text, href }: AuthSwitchLinkProps) {
  const searchParams = useSearchParams();

  let hrefWithNextPath = href;
  if (searchParams.size > 0) {
    hrefWithNextPath = `${href}?${searchParams.toString()}`;
  }

  return (
    <Link href={hrefWithNextPath} className="flex items-center gap-1 font-semibold text-[#376E50] hover:underline">
      {text}
      <ArrowRight className="size-4" aria-hidden="true" />
    </Link>
  );
}
