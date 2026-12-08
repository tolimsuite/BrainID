import type { TrendPoint } from "@brainid/api-client";

import { i18n } from "../../../../i18n";
import { trendLabels, trendSuccessValues, trendTotal } from "../model";
import { AreaChart } from "../../../../components/charts/area-chart";
import { Panel } from "../../../../components/charts/panel";

interface TrendPanelProps {
  days: 7 | 30;
  onDaysChange: (days: 7 | 30) => void;
  trend: TrendPoint[];
}

export function TrendPanel({ days, onDaysChange, trend }: Readonly<TrendPanelProps>) {
  return (
    <Panel
      action={<RangeTabs days={days} onDaysChange={onDaysChange} />}
      className="md:col-span-2 lg:row-span-2"
      description={i18n.t("console.overview.trend.description")}
      title={i18n.t("console.overview.trend.title")}
    >
      <p className="text-3xl font-semibold tracking-tight tabular-nums">
        {i18n.formatNumber(trendTotal(trend))}
      </p>
      <p className="mt-1 text-xs text-muted-foreground">
        {i18n.t("console.overview.trend.total")}
      </p>
      <AreaChart
        className="mt-5 min-h-44 flex-1"
        labels={trendLabels(trend)}
        points={trendSuccessValues(trend)}
      />
    </Panel>
  );
}

function RangeTabs({
  days,
  onDaysChange
}: Readonly<{ days: 7 | 30; onDaysChange: (days: 7 | 30) => void }>) {
  return (
    <div
      aria-label={i18n.t("console.overview.trend.rangeLabel")}
      className="flex items-center gap-1 rounded-lg bg-muted p-1 text-xs"
      role="group"
    >
      {(
        [
          { key: 7, label: i18n.t("console.overview.trend.range7") },
          { key: 30, label: i18n.t("console.overview.trend.range30") }
        ] as const
      ).map((option) => (
        <button
          aria-pressed={days === option.key}
          className={
            days === option.key
              ? "rounded-md bg-card px-2.5 py-1 font-medium text-foreground shadow-sm"
              : "rounded-md px-2.5 py-1 font-medium text-muted-foreground hover:text-foreground"
          }
          key={option.key}
          type="button"
          onClick={() => onDaysChange(option.key)}
        >
          {option.label}
        </button>
      ))}
    </div>
  );
}