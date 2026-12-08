import { Panel } from "../../../../components/charts/panel";
import { i18n } from "../../../../i18n";
import { MAP_SCOPES, REQUEST_RANGES } from "../model";
import type { MapBucket, MapScope, RequestRange } from "../model";
import { ChinaMap } from "./china-map";
import { TabGroup } from "../../../../components/tab-group";
import { WorldMap } from "./world-map";

interface RequestMapPanelProps {
  buckets: MapBucket[];
  chinaValues: Map<string, number>;
  max: number;
  onRangeChange: (range: RequestRange) => void;
  onScopeChange: (scope: MapScope) => void;
  range: RequestRange;
  scope: MapScope;
  worldValues: Map<string, number>;
}

export function RequestMapPanel({
  buckets,
  chinaValues,
  max,
  onRangeChange,
  onScopeChange,
  range,
  scope,
  worldValues
}: Readonly<RequestMapPanelProps>) {
  return (
    <Panel
      action={
        <div className="flex flex-wrap items-center justify-end gap-2">
          <TabGroup
            ariaLabel={i18n.t("console.apiRequests.map.scopeLabel")}
            onChange={onScopeChange}
            options={MAP_SCOPES.map((key) => ({
              key,
              label: i18n.t(`console.apiRequests.map.${key}`)
            }))}
            value={scope}
          />
          <TabGroup
            ariaLabel={i18n.t("console.apiRequests.ranges.label")}
            onChange={onRangeChange}
            options={REQUEST_RANGES.map((key) => ({
              key,
              label: i18n.t(`console.apiRequests.ranges.${key}`)
            }))}
            value={range}
          />
        </div>
      }
      title={i18n.t("console.apiRequests.map.title")}
    >
      <div className="flex flex-1 flex-col gap-3">
        {scope === "china" ? (
          <ChinaMap buckets={buckets} max={max} values={chinaValues} />
        ) : (
          <WorldMap buckets={buckets} max={max} values={worldValues} />
        )}
        <ul className="flex flex-wrap items-center justify-center gap-x-4 gap-y-1.5 text-[11px] text-muted-foreground">
          {buckets.map((bucket) => (
            <li className="flex items-center gap-1.5" key={bucket.label}>
              <span
                aria-hidden="true"
                className="size-2.5 rounded-[2px]"
                style={{ backgroundColor: bucket.color }}
              />
              {bucket.label}
            </li>
          ))}
        </ul>
      </div>
    </Panel>
  );
}