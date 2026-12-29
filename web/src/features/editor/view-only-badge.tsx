import { Lock } from "lucide-react";

// Shown to viewers in place of the drawing tools.
export function ViewOnlyBadge() {
  return (
    <span className="inline-flex items-center gap-1.5 rounded-md bg-amber-100 px-3 py-1.5 text-sm font-medium text-green-900">
      <Lock className="size-4" aria-hidden="true" />
      View only
    </span>
  );
}
