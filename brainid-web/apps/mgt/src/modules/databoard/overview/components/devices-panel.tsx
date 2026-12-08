import type { DeviceCount } from "@brainid/api-client";

import { i18n } from "../../../../i18n";
import { BarList } from "../../../../components/charts/bar-list";
import { Panel } from "../../../../components/charts/panel";
import { PanelEmpty } from "../../../../components/charts/panel-empty";

const DEVICE_LABEL_KEYS: Record<string, string> = {
  DESKTOP: "console.overview.devices.desktop",
  MOBILE: "console.overview.devices.mobile",
  TABLET: "console.overview.devices.tablet"
};

export function DevicesPanel({ items }: Readonly<{ items: DeviceCount[] }>) {
  return (
    <Panel
      description={i18n.t("console.overview.devices.description")}
      title={i18n.t("console.overview.devices.title")}
    >
      {items.length === 0 ? (
        <PanelEmpty message={i18n.t("console.overview.devices.empty")} />
      ) : (
        <BarList
          entries={items.map((item) => ({
            key: item.device,
            label: i18n.t(DEVICE_LABEL_KEYS[item.device] ?? item.device),
            value: Number(item.count)
          }))}
        />
      )}
    </Panel>
  );
}