import type { RedisCommandCount } from "@brainid/api-client";

import { Panel } from "../../../../components/charts/panel";
import { PanelEmpty } from "../../../../components/charts/panel-empty";
import { i18n } from "../../../../i18n";
import { DonutChart } from "../../../../components/charts/donut-chart";
import { commandSlices } from "../model";

interface CommandsPanelProps {
  className?: string;
  commands: RedisCommandCount[];
  totalCommands: number;
}

export function CommandsPanel({ className, commands, totalCommands }: Readonly<CommandsPanelProps>) {
  const slices = commandSlices(commands);

  return (
    <Panel
      className={className}
      description={i18n.t("console.redis.commands.description")}
      title={i18n.t("console.redis.commands.title")}
    >
      {slices.length === 0 ? (
        <PanelEmpty message={i18n.t("console.redis.commands.empty")} />
      ) : (
        <div className="flex flex-1 flex-col items-center gap-4">
          <DonutChart
            centerLabel={i18n.t("console.redis.commands.center")}
            centerValue={i18n.formatNumber(totalCommands)}
            slices={slices}
          />
          <ul className="grid w-full grid-cols-2 gap-x-5 gap-y-1.5 text-xs">
            {slices.map((slice) => (
              <li className="flex items-center gap-2" key={slice.label}>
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
          <p className="text-xs text-muted-foreground">
            {i18n.t("console.redis.commands.total", {
              count: i18n.formatNumber(totalCommands)
            })}
          </p>
        </div>
      )}
    </Panel>
  );
}