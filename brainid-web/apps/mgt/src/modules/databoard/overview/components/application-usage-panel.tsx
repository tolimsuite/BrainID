import type { ApplicationUsage } from "@brainid/api-client";

import { i18n } from "../../../../i18n";
import { BarList } from "../../../../components/charts/bar-list";
import { Panel } from "../../../../components/charts/panel";
import { PanelEmpty } from "../../../../components/charts/panel-empty";

export function ApplicationUsagePanel({ items }: Readonly<{ items: ApplicationUsage[] }>) {
  return (
    <Panel
      description={i18n.t("console.overview.applications.description")}
      title={i18n.t("console.overview.applications.title")}
    >
      {items.length === 0 ? (
        <PanelEmpty message={i18n.t("console.overview.applications.empty")} />
      ) : (
        <BarList
          entries={items.map((item) => ({
            key: item.clientId,
            label: item.name,
            value: Number(item.count)
          }))}
        />
      )}
    </Panel>
  );
}