interface MetricTileProps {
  label: string;
  value: string;
}

export function MetricTile({ label, value }: Readonly<MetricTileProps>) {
  return (
    <section className="flex flex-col rounded-xl border border-border bg-card p-4 text-card-foreground shadow-sm">
      <p className="text-xs text-muted-foreground">{label}</p>
      <p className="mt-2 text-xl font-semibold tracking-tight tabular-nums">{value}</p>
    </section>
  );
}