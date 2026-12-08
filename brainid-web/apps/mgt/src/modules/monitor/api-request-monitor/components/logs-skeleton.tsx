import { i18n } from "../../../../i18n";

export function LogsSkeleton() {
  return (
    <div
      aria-label={i18n.t("console.apiRequestMonitor.table.loading")}
      className="rounded-xl border border-border bg-card shadow-sm"
      role="status"
    >
      <div className="border-b border-border p-4">
        <div className="h-8 w-64 animate-pulse rounded-md bg-muted" />
      </div>
      <div className="flex flex-col">
        {Array.from({ length: 6 }, (_, index) => (
          <div className="border-b border-border/60 p-4 last:border-0" key={index}>
            <div className="h-4 w-full animate-pulse rounded bg-muted" />
            <div className="mt-2 h-3 w-2/3 animate-pulse rounded bg-muted" />
          </div>
        ))}
      </div>
    </div>
  );
}