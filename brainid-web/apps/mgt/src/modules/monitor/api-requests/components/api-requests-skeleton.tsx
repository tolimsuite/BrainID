import { i18n } from "../../../../i18n";

export function ApiRequestsSkeleton() {
  return (
    <div
      aria-label={i18n.t("console.apiRequests.loading")}
      className="flex flex-col gap-4"
      role="status"
    >
      <div className="grid grid-cols-2 gap-4 md:grid-cols-3 xl:grid-cols-6">
        {Array.from({ length: 6 }, (_, index) => (
          <div className="h-20 animate-pulse rounded-xl bg-muted" key={index} />
        ))}
      </div>
      <div className="grid gap-4 xl:grid-cols-12">
        <div className="h-[540px] animate-pulse rounded-xl bg-muted xl:col-span-3" />
        <div className="flex flex-col gap-4 xl:col-span-6">
          <div className="h-[360px] animate-pulse rounded-xl bg-muted" />
          <div className="h-56 animate-pulse rounded-xl bg-muted" />
        </div>
        <div className="flex flex-col gap-4 xl:col-span-3">
          <div className="h-72 animate-pulse rounded-xl bg-muted" />
          <div className="h-64 animate-pulse rounded-xl bg-muted" />
        </div>
      </div>
    </div>
  );
}