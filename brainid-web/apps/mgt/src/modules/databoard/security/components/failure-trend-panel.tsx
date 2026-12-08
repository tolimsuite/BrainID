import type { FailureTrendPoint } from "@brainid/api-client";

import { AreaChart } from "../../../../components/charts/area-chart";
import { Panel } from "../../../../components/charts/panel";
import { i18n } from "../../../../i18n";
import { failureLabels, failureTotal, failureValues } from "../model";

interface FailureTrendPanelProps {
  days: 7 | 30;
  onDaysChange: (days: 7 | 30) => void;
  trend: FailureTrendPoint[];
}

export function FailureTrendPanel({ days, onDaysChange, trend }: Readonly<FailureTrendPanelProps>) {
  return (
    <Panel
      action={<RangeTabs days={days} onDaysChange={onDaysChange} />}
      className="md:col-span-2 lg:row-span-2"
      description={i18n.t("console.security.trend.description")}
      title={i18n.t("console.security.trend.title")}
    >
      <p className="text-3xl font-semibold tracking-tight tabular-nums">
        {i18n.formatNumber(failureTotal(trend))}
      </p>
      <p className="mt-1 text-xs text-muted-foreground">
        {i18n.t("console.security.trend.total")}
      </p>
      <AreaChart
        className="mt-5 min-h-44 flex-1"
        labels={failureLabels(trend)}
        points={failureValues(trend)}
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
      aria-label={i18n.t("console.security.trend.rangeLabel")}
      className="flex items-center gap-1 rounded-lg bg-muted p-1 text-xs"
      role="group"
    >
      {(
        [
          { key: 7, label: i18n.t("console.security.trend.range7") },
          { key: 30, label: i18n.t("console.security.trend.range30") }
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