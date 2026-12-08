import { DonutChart } from "../../../../components/charts/donut-chart";
import { Panel } from "../../../../components/charts/panel";
import { PanelEmpty } from "../../../../components/charts/panel-empty";
import { i18n } from "../../../../i18n";
import type { DurationSlice } from "../model";

interface DurationPanelProps {
  className?: string;
  slices: DurationSlice[];
}

export function DurationPanel({ className, slices }: Readonly<DurationPanelProps>) {
  const total = slices.reduce((sum, slice) => sum + slice.value, 0);

  return (
    <Panel
      className={className}
      description={i18n.t("console.apiRequests.duration.description")}
      title={i18n.t("console.apiRequests.duration.title")}
    >
      {total === 0 ? (
        <PanelEmpty message={i18n.t("console.apiRequests.duration.empty")} />
      ) : (
        <div className="flex flex-1 flex-col items-center justify-center gap-4">
          <DonutChart
            centerLabel={i18n.t("console.apiRequests.duration.center")}
            centerValue={i18n.formatNumber(total)}
            slices={slices}
          />
          <ul className="grid w-full grid-cols-2 gap-x-4 gap-y-1.5 text-xs">
            {slices.map((slice) => (
              <li className="flex items-center gap-1.5" key={slice.label}>
                <span
                  aria-hidden="true"
                  className="size-2 shrink-0 rounded-full"
                  style={{ backgroundColor: slice.color }}
                />
                <span className="min-w-0 truncate text-muted-foreground">{slice.label}</span>
                <span className="ml-auto shrink-0 font-medium tabular-nums">
                  {i18n.formatNumber(slice.value)}
                </span>
              </li>
            ))}
          </ul>
        </div>
      )}
    </Panel>
  );
}