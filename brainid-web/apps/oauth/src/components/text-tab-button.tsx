import { cn } from "@brainid/share-ui";
import type { ReactNode } from "react";

interface TextTabButtonProps {
  active: boolean;
  children: ReactNode;
  onSelect: () => void;
}

export function TextTabButton({ active, children, onSelect }: Readonly<TextTabButtonProps>) {
  return (
    <button
      aria-pressed={active}
      className={cn(
        "rounded-md text-lg transition-colors outline-none focus-visible:ring-3 focus-visible:ring-ring/50",
        active
          ? "font-semibold text-foreground"
          : "font-medium text-muted-foreground hover:text-foreground"
      )}
      type="button"
      onClick={onSelect}
    >
      {children}
    </button>
  );
}