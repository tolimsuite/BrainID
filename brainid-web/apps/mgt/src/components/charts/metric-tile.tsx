import { cn } from "@brainid/share-ui";

export type MetricTone =
  | "default"
  | "blue"
  | "violet"
  | "amber"
  | "cyan"
  | "green"
  | "red";

const TONE_CLASSES: Record<MetricTone, string> = {
  default: "text-foreground",
  blue: "text-chart-2",
  violet: "text-chart-4",
  amber: "text-warning",
  cyan: "text-info",
  green: "text-success",
  red: "text-destructive"
};

interface MetricTileProps {
  label: string;
  tone?: MetricTone;
  unit?: string;
  value: string;
}

export function MetricTile({ label, tone = "default", unit, value }: Readonly<MetricTileProps>) {
  return (
    <section className="flex flex-col rounded-xl border border-border bg-card p-4 text-card-foreground shadow-sm">
      <p className="text-xs text-muted-foreground">{label}</p>
      <p
        className={cn(
          "mt-2 text-xl font-semibold tracking-tight tabular-nums",
          TONE_CLASSES[tone]
        )}
      >
        {value}
        {unit ? (
          <span className="ml-1 text-xs font-normal text-muted-foreground">{unit}</span>
        ) : null}
      </p>
    </section>
  );
}