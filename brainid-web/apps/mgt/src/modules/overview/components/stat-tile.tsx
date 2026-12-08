import type { ReactNode } from "react";

interface StatTileProps {
  children?: ReactNode;
  hint?: string;
  label: string;
  value: string;
}

export function StatTile({ children, hint, label, value }: Readonly<StatTileProps>) {
  return (
    <section className="flex flex-col rounded-xl border border-border bg-card p-5 text-card-foreground shadow-sm">
      <p className="text-sm text-muted-foreground">{label}</p>
      <p className="mt-3 text-3xl font-semibold tracking-tight tabular-nums">{value}</p>
      {hint ? <p className="mt-1 text-xs text-muted-foreground">{hint}</p> : null}
      {children ? <div className="mt-3 flex-1">{children}</div> : null}
    </section>
  );
}