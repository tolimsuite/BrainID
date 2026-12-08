import type { LoginMethodCount } from "@brainid/api-client";

import { i18n } from "../../../../i18n";
import { methodLabelKey } from "../../../../lib/login-methods";
import { BarList } from "../../../../components/charts/bar-list";
import { Panel } from "../../../../components/charts/panel";
import { PanelEmpty } from "../../../../components/charts/panel-empty";

export function LoginMethodsPanel({ items }: Readonly<{ items: LoginMethodCount[] }>) {
  return (
    <Panel
      description={i18n.t("console.overview.methods.description")}
      title={i18n.t("console.overview.methods.title")}
    >
      {items.length === 0 ? (
        <PanelEmpty message={i18n.t("console.overview.methods.empty")} />
      ) : (
        <BarList
          entries={items.map((item) => ({
            key: item.method,
            label: i18n.t(methodLabelKey(item.method)),
            value: Number(item.count)
          }))}
        />
      )}
    </Panel>
  );
}