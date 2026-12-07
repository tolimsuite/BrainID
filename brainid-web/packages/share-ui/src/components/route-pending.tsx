import { cn } from 'cn';

import { Skeleton } from './ui/skeleton';

type RoutePendingProps = {
  label: string;
  className?: string;
};

function RoutePending({ label, className }: RoutePendingProps) {
  return (
    <div
      role="status"
      aria-live="polite"
      aria-busy="true"
      data-slot="route-pending"
      className={cn('mx-auto flex w-full max-w-md flex-col gap-4 px-6 py-16', className)}
    >
      <p className="text-sm font-medium text-muted-foreground">{label}</p>
      <div aria-hidden="true" className="flex flex-col gap-2">
        <Skeleton className="h-5 w-40" />
        <Skeleton className="h-4 w-full" />
        <Skeleton className="h-4 w-4/5" />
      </div>
    </div>
  );
}

export { RoutePending };
export type { RoutePendingProps };
