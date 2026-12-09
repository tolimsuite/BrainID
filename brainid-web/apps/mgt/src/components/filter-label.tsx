import type { ReactNode } from "react";

export function FilterLabel({ children }: Readonly<{ children: ReactNode }>) {
  return (
    <span className="w-20 shrink-0 text-right text-sm text-muted-foreground">{children}</span>
  );
}
