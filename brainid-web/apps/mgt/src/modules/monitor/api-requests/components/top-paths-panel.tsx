import { BarList } from "../../../../components/charts/bar-list";
import type { BarListEntry } from "../../../../components/charts/bar-list";
import { Panel } from "../../../../components/charts/panel";
import { PanelEmpty } from "../../../../components/charts/panel-empty";
import { i18n } from "../../../../i18n";

interface TopPathsPanelProps {
  className?: string;
  entries: BarListEntry[];
}

export function TopPathsPanel({ className, entries }: Readonly<TopPathsPanelProps>) {
  return (
    <Panel
      className={className}
      description={i18n.t("console.apiRequests.topPaths.description")}
      title={i18n.t("console.apiRequests.topPaths.title")}
    >
      {entries.length === 0 ? (
        <PanelEmpty message={i18n.t("console.apiRequests.topPaths.empty")} />
      ) : (
        <BarList entries={entries} />
      )}
    </Panel>
  );
}