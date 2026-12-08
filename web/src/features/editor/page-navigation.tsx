"use client";

import { ChevronLeft, ChevronRight } from "lucide-react";

import { Button } from "@/components/ui/button";

type PageNavigationProps = {
  pageNumber: number;
  pageCount: number;
  onPageChange: (pageNumber: number) => void;
};

// Previous / next page buttons and "page 2 / 12".
export function PageNavigation({ pageNumber, pageCount, onPageChange }: PageNavigationProps) {
  const isFirstPage = pageNumber <= 1;
  const isLastPage = pageNumber >= pageCount;

  return (
    <div className="flex items-center gap-1">
      <Button
        variant="ghost"
        size="icon-sm"
        aria-label="Previous page"
        disabled={isFirstPage}
        onClick={() => onPageChange(pageNumber - 1)}
      >
        <ChevronLeft />
      </Button>
      <span className="min-w-20 text-center text-sm tabular-nums">
        page {pageNumber} / {pageCount}
      </span>
      <Button
        variant="ghost"
        size="icon-sm"
        aria-label="Next page"
        disabled={isLastPage}
        onClick={() => onPageChange(pageNumber + 1)}
      >
        <ChevronRight />
      </Button>
    </div>
  );
}
