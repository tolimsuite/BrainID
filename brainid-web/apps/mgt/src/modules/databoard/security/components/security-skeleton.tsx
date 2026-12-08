import { i18n } from "../../../../i18n";

export function SecuritySkeleton() {
  return (
    <div
      aria-label={i18n.t("console.security.loading")}
      className="grid grid-cols-1 gap-4 md:grid-cols-2 lg:grid-cols-4"
      role="status"
    >
      <div className="h-80 animate-pulse rounded-xl bg-muted md:col-span-2 lg:row-span-2" />
      <div className="h-28 animate-pulse rounded-xl bg-muted" />
      <div className="h-28 animate-pulse rounded-xl bg-muted" />
      <div className="h-60 animate-pulse rounded-xl bg-muted" />
      <div className="h-60 animate-pulse rounded-xl bg-muted" />
      <div className="h-60 animate-pulse rounded-xl bg-muted md:col-span-2" />
      <div className="h-60 animate-pulse rounded-xl bg-muted md:col-span-2" />
    </div>
  );
}