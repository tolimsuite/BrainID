import type { SecurityEventCount } from "@brainid/api-client";

import { Panel } from "../../../../components/charts/panel";
import { PanelEmpty } from "../../../../components/charts/panel-empty";
import { i18n } from "../../../../i18n";
import { eventLabelKey } from "../model";

export function SecurityEventsPanel({ items }: Readonly<{ items: SecurityEventCount[] }>) {
  return (
    <Panel
      description={i18n.t("console.security.events.description")}
      title={i18n.t("console.security.events.title")}
    >
      {items.length === 0 ? (
        <PanelEmpty message={i18n.t("console.security.events.empty")} />
      ) : (
        <ul className="flex flex-col divide-y divide-border">
          {items.map((item) => (
            <li
              className="flex items-center justify-between gap-3 py-2 text-sm first:pt-0 last:pb-0"
              key={item.eventCode}
            >
              <span className="min-w-0 truncate text-muted-foreground">
                {i18n.t(eventLabelKey(item.eventCode))}
              </span>
              <span className="shrink-0 font-medium tabular-nums">
                {i18n.formatNumber(Number(item.count))}
              </span>
            </li>
          ))}
        </ul>
      )}
    </Panel>
  );
}