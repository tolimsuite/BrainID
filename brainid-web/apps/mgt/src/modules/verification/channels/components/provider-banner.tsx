import type { ReactNode } from "react";

export function ProviderBanner({
  description,
  icon,
  title
}: Readonly<{ description: string; icon: ReactNode; title: string }>) {
  return (
    <div className="flex items-start gap-4 rounded-xl border border-border bg-muted/20 px-6 py-5">
      <div className="shrink-0">{icon}</div>
      <div className="min-w-0">
        <h2 className="text-base font-semibold leading-6">{title}</h2>
        <p className="mt-1 text-sm leading-6 text-muted-foreground">{description}</p>
      </div>
    </div>
  );
}