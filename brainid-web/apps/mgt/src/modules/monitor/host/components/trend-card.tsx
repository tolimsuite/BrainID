import { Panel } from "../../../../components/charts/panel";
import { PanelEmpty } from "../../../../components/charts/panel-empty";
import { i18n } from "../../../../i18n";
import { LineChart } from "./line-chart";
import type { LineSeries } from "./line-chart";
import type { ReactNode } from "react";

interface TrendCardProps {
  action?: ReactNode;
  className?: string;
  description: string;
  formatY?: (value: number) => string;
  labels: string[];
  max: number;
  series: LineSeries[];
  title: string;
}

export function TrendCard({
  action,
  className,
  description,
  formatY,
  labels,
  max,
  series,
  title
}: Readonly<TrendCardProps>) {
  return (
    <Panel action={action} className={className} description={description} title={title}>
      {labels.length === 0 ? (
        <PanelEmpty message={i18n.t("console.host.trends.empty")} />
      ) : (
        <LineChart formatY={formatY} labels={labels} max={max} series={series} />
      )}
    </Panel>
  );
}