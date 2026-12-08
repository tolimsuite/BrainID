import type { TrendPoint } from "@brainid/api-client";

import { i18n } from "../../../../i18n";
import { trendFailureValues, trendSuccessValues } from "../model";
import { Panel } from "../../../../components/charts/panel";

export function DailyLoginsPanel({ trend }: Readonly<{ trend: TrendPoint[] }>) {
  const successes = trendSuccessValues(trend);
  const failures = trendFailureValues(trend);
  const max = Math.max(...trend.map((point) => Number(point.success) + Number(point.failure)), 1);

  return (
    <Panel
      action={
        <div className="flex items-center gap-3 text-xs text-muted-foreground">
          <Legend className="bg-chart-2" label={i18n.t("console.overview.dailyLogins.success")} />
          <Legend
            className="bg-destructive/50"
            label={i18n.t("console.overview.dailyLogins.failure")}
          />
        </div>
      }
      className="md:col-span-2"
      description={i18n.t("console.overview.dailyLogins.description")}
      title={i18n.t("console.overview.dailyLogins.title")}
    >
      <div className="flex h-36 items-end gap-1">
        {trend.map((point, index) => {
          const success = successes[index];
          const failure = failures[index];
          return (
            <div
              className="flex h-full flex-1 flex-col justify-end gap-0.5"
              key={point.date}
              title={`${point.date}: ${success} / ${failure}`}
            >
              {failure > 0 ? (
                <div
                  className="w-full rounded-t-sm bg-destructive/50"
                  style={{ height: `${(failure / max) * 100}%` }}
                />
              ) : null}
              <div
                className="w-full rounded-sm bg-chart-2"
                style={{ height: `${(success / max) * 100}%` }}
              />
            </div>
          );
        })}
      </div>
    </Panel>
  );
}

function Legend({ className, label }: Readonly<{ className: string; label: string }>) {
  return (
    <span className="flex items-center gap-1.5">
      <span aria-hidden="true" className={`size-2 rounded-full ${className}`} />
      {label}
    </span>
  );
}