import type { RecentLogin } from "@brainid/api-client";

import { i18n } from "../../../../i18n";
import { methodLabelKey } from "../../../../lib/login-methods";
import { Panel } from "../../../../components/charts/panel";
import { PanelEmpty } from "../../../../components/charts/panel-empty";

export function RecentLoginsPanel({ items }: Readonly<{ items: RecentLogin[] }>) {
  return (
    <Panel
      className="md:col-span-2"
      description={i18n.t("console.overview.recent.description", { count: items.length })}
      title={i18n.t("console.overview.recent.title")}
    >
      {items.length === 0 ? (
        <PanelEmpty message={i18n.t("console.overview.recent.empty")} />
      ) : (
        <ul className="flex flex-col divide-y divide-border">
          {items.map((item) => (
            <li
              className="flex items-center gap-3 py-2.5 first:pt-0 last:pb-0"
              key={`${item.accountName}-${item.occurredAt}`}
            >
              <span
                aria-hidden="true"
                className="flex size-8 shrink-0 items-center justify-center rounded-full bg-muted text-xs font-semibold text-muted-foreground"
              >
                {Array.from(item.accountName)[0]?.toUpperCase() ?? "?"}
              </span>
              <div className="min-w-0 flex-1">
                <p className="truncate text-sm font-medium">{item.accountName}</p>
                <p className="truncate text-xs text-muted-foreground">
                  {i18n.t(methodLabelKey(item.method))}
                </p>
              </div>
              <span className="shrink-0 text-xs text-muted-foreground tabular-nums">
                {i18n.formatDate(item.occurredAt, { hour: "2-digit", minute: "2-digit" })}
              </span>
            </li>
          ))}
        </ul>
      )}
    </Panel>
  );
}