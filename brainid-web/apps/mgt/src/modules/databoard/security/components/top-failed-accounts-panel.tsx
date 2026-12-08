import type { FailedAccount } from "@brainid/api-client";

import { BarList } from "../../../../components/charts/bar-list";
import { Panel } from "../../../../components/charts/panel";
import { PanelEmpty } from "../../../../components/charts/panel-empty";
import { i18n } from "../../../../i18n";

export function TopFailedAccountsPanel({ items }: Readonly<{ items: FailedAccount[] }>) {
  return (
    <Panel
      className="md:col-span-2"
      description={i18n.t("console.security.topAccounts.description")}
      title={i18n.t("console.security.topAccounts.title")}
    >
      {items.length === 0 ? (
        <PanelEmpty message={i18n.t("console.security.topAccounts.empty")} />
      ) : (
        <BarList
          entries={items.map((item) => ({
            key: item.accountName,
            label: item.accountName,
            value: Number(item.count)
          }))}
        />
      )}
    </Panel>
  );
}