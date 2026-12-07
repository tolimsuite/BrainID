import type { ComponentType } from 'react';

import { Card, CardContent } from '@brainid/share-ui';

export type MetricCardProps = {
  label: string;
  value: number | undefined;
  icon: ComponentType<{ className?: string }>;
};

export function MetricCard({ label, value, icon: Icon }: MetricCardProps) {
  return (
    <Card>
      <CardContent className="flex items-center gap-3">
        <span className="grid size-10 shrink-0 place-items-center rounded-xl bg-brand-soft text-brand">
          <Icon className="size-5" />
        </span>
        <div className="min-w-0">
          <p className="truncate text-xs text-muted-foreground">{label}</p>
          <p className="text-2xl font-semibold tabular-nums">{value ?? 0}</p>
        </div>
      </CardContent>
    </Card>
  );
}
