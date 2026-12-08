import type { ReactNode } from "react";

import { LineChart } from "./line-chart";
import type { LineSeries } from "./line-chart";
import { Panel } from "./panel";
import { PanelEmpty } from "./panel-empty";

interface TrendCardProps {
  action?: ReactNode;
  className?: string;
  description: string;
  emptyMessage: string;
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
  emptyMessage,
  formatY,
  labels,
  max,
  series,
  title
}: Readonly<TrendCardProps>) {
  return (
    <Panel action={action} className={className} description={description} title={title}>
      {labels.length === 0 ? (
        <PanelEmpty message={emptyMessage} />
      ) : (
        <LineChart formatY={formatY} labels={labels} max={max} series={series} />
      )}
    </Panel>
  );
}