import type { RecentFailure } from "@brainid/api-client";

import { Panel } from "../../../../components/charts/panel";
import { PanelEmpty } from "../../../../components/charts/panel-empty";
import { i18n } from "../../../../i18n";
import { methodLabelKey } from "../../../../lib/login-methods";
import { reasonLabelKey } from "../model";

export function RecentFailuresPanel({ items }: Readonly<{ items: RecentFailure[] }>) {
  return (
    <Panel
      className="md:col-span-2"
      description={i18n.t("console.security.recent.description", { count: items.length })}
      title={i18n.t("console.security.recent.title")}
    >
      {items.length === 0 ? (
        <PanelEmpty message={i18n.t("console.security.recent.empty")} />
      ) : (
        <ul className="flex flex-col divide-y divide-border">
          {items.map((item) => {
            const accountName = item.accountName ?? i18n.t("console.security.recent.unknownAccount");
            return (
              <li
                className="flex items-center gap-3 py-2.5 first:pt-0 last:pb-0"
                key={`${accountName}-${item.occurredAt}`}
              >
                <span
                  aria-hidden="true"
                  className="flex size-8 shrink-0 items-center justify-center rounded-full bg-destructive/10 text-xs font-semibold text-destructive"
                >
                  {Array.from(accountName)[0]?.toUpperCase() ?? "?"}
                </span>
                <div className="min-w-0 flex-1">
                  <p className="truncate text-sm font-medium">{accountName}</p>
                  <p className="truncate text-xs text-muted-foreground">
                    {i18n.t(methodLabelKey(item.method))} · {i18n.t(reasonLabelKey(item.reason))}
                  </p>
                </div>
                <span className="shrink-0 text-xs text-muted-foreground tabular-nums">
                  {i18n.formatDate(item.occurredAt, {
                    month: "2-digit",
                    day: "2-digit",
                    hour: "2-digit",
                    minute: "2-digit"
                  })}
                </span>
              </li>
            );
          })}
        </ul>
      )}
    </Panel>
  );
}