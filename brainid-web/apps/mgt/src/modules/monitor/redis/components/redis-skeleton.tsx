import { i18n } from "../../../../i18n";

export function RedisSkeleton() {
  return (
    <div
      aria-label={i18n.t("console.redis.loading")}
      className="flex flex-col gap-4"
      role="status"
    >
      <div className="grid grid-cols-2 gap-4 md:grid-cols-3 xl:grid-cols-6">
        {Array.from({ length: 6 }, (_, index) => (
          <div className="h-20 animate-pulse rounded-xl bg-muted" key={index} />
        ))}
      </div>
      <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-4">
        <div className="h-56 animate-pulse rounded-xl bg-muted" />
        <div className="h-56 animate-pulse rounded-xl bg-muted" />
        <div className="h-56 animate-pulse rounded-xl bg-muted md:col-span-2 lg:row-span-2" />
        <div className="h-56 animate-pulse rounded-xl bg-muted" />
        <div className="h-56 animate-pulse rounded-xl bg-muted" />
      </div>
      <div className="grid gap-4 lg:grid-cols-3">
        {Array.from({ length: 3 }, (_, index) => (
          <div className="h-52 animate-pulse rounded-xl bg-muted" key={index} />
        ))}
      </div>
    </div>
  );
}