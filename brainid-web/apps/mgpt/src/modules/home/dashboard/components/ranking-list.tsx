import { Progress } from '@brainid/share-ui';

export function RankingList({ items }: { items: { name: string; value: number }[] }) {
  const maximum = Math.max(...items.map((item) => item.value), 1);

  return (
    <div className="space-y-3">
      {items.slice(0, 6).map((item) => (
        <div key={item.name} className="space-y-1.5">
          <div className="flex items-center justify-between gap-2 text-xs">
            <span className="truncate font-medium">{item.name}</span>
            <span className="shrink-0 tabular-nums text-muted-foreground">{item.value}</span>
          </div>
          <Progress
            value={Math.round((item.value / maximum) * 100)}
            aria-label={`${item.name}: ${item.value}`}
          />
        </div>
      ))}
    </div>
  );
}
