import type { ReactNode } from "react";

export function InfoBox({ children }: Readonly<{ children: ReactNode }>) {
  return (
    <div className="max-w-3xl rounded-md border border-border bg-muted/40 px-4 py-3 text-xs leading-6 text-muted-foreground">
      {children}
    </div>
  );
}