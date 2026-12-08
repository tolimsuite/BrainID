import { i18n } from "../../../i18n";

export interface BarListEntry {
  key: string;
  label: string;
  value: number;
}

export function BarList({ entries }: Readonly<{ entries: BarListEntry[] }>) {
  const max = Math.max(...entries.map((entry) => entry.value), 1);

  return (
    <ul className="flex flex-col gap-3">
      {entries.map((entry) => (
        <li key={entry.key}>
          <div className="flex items-center justify-between gap-3 text-xs">
            <span className="truncate text-muted-foreground">{entry.label}</span>
            <span className="shrink-0 font-medium tabular-nums">
              {i18n.formatNumber(entry.value)}
            </span>
          </div>
          <div className="mt-1.5 h-1.5 overflow-hidden rounded-full bg-muted">
            <div
              className="h-full rounded-full bg-chart-2"
              style={{ width: `${Math.max((entry.value / max) * 100, 2)}%` }}
            />
          </div>
        </li>
      ))}
    </ul>
  );
}