import { cn } from "@brainid/share-ui";
import type { ReactNode } from "react";

interface PanelProps {
  action?: ReactNode;
  children: ReactNode;
  className?: string;
  description?: string;
  title?: string;
}

export function Panel({ action, children, className, description, title }: Readonly<PanelProps>) {
  return (
    <section
      className={cn(
        "flex flex-col rounded-xl border border-border bg-card p-5 text-card-foreground shadow-sm",
        className
      )}
    >
      {title || action ? (
        <div className="flex items-start justify-between gap-3">
          <div className="min-w-0">
            {title ? <h2 className="text-base font-semibold">{title}</h2> : null}
            {description ? (
              <p className="mt-0.5 text-sm text-muted-foreground">{description}</p>
            ) : null}
          </div>
          {action ? <div className="shrink-0">{action}</div> : null}
        </div>
      ) : null}
      <div className="mt-4 flex min-h-0 flex-1 flex-col">{children}</div>
    </section>
  );
}