import type { FailureReasonCount } from "@brainid/api-client";

import { BarList } from "../../../../components/charts/bar-list";
import { Panel } from "../../../../components/charts/panel";
import { PanelEmpty } from "../../../../components/charts/panel-empty";
import { i18n } from "../../../../i18n";
import { reasonLabelKey } from "../model";

export function FailureReasonsPanel({ items }: Readonly<{ items: FailureReasonCount[] }>) {
  return (
    <Panel
      description={i18n.t("console.security.reasons.description")}
      title={i18n.t("console.security.reasons.title")}
    >
      {items.length === 0 ? (
        <PanelEmpty message={i18n.t("console.security.reasons.empty")} />
      ) : (
        <BarList
          entries={items.map((item) => ({
            key: item.reason ?? "OTHER",
            label: i18n.t(reasonLabelKey(item.reason)),
            value: Number(item.count)
          }))}
        />
      )}
    </Panel>
  );
}