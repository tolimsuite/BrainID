import { Panel } from "../../../../components/charts/panel";
import { PanelEmpty } from "../../../../components/charts/panel-empty";
import { i18n } from "../../../../i18n";
import type { MapScope, RankedEntry } from "../model";

interface RegionRankingPanelProps {
  className?: string;
  entries: RankedEntry[];
  overseas: number;
  scope: MapScope;
  unlocated: number;
}

export function RegionRankingPanel({
  className,
  entries,
  overseas,
  scope,
  unlocated
}: Readonly<RegionRankingPanelProps>) {
  const title =
    scope === "china"
      ? i18n.t("console.apiRequests.ranking.provinceTitle")
      : i18n.t("console.apiRequests.ranking.countryTitle");

  return (
    <Panel className={className} description={i18n.t("console.apiRequests.ranking.description")} title={title}>
      {entries.length === 0 ? (
        <PanelEmpty message={i18n.t("console.apiRequests.ranking.empty")} />
      ) : (
        <ol className="flex max-h-[540px] flex-col overflow-y-auto pr-1">
          {entries.map((entry, index) => (
            <li
              className="flex items-center gap-2.5 rounded-md px-1.5 py-0.5 text-xs"
              key={entry.key}
            >
              <span className="w-5 shrink-0 text-right tabular-nums text-muted-foreground">
                {index + 1}
              </span>
              <span className="min-w-0 flex-1 truncate">{entry.label}</span>
              <span className="shrink-0 font-medium tabular-nums">
                {i18n.formatNumber(entry.value)}
              </span>
            </li>
          ))}
        </ol>
      )}
      <div className="mt-auto flex items-center justify-between gap-3 border-t border-border pt-3 text-xs text-muted-foreground">
        <span>
          {i18n.t("console.apiRequests.ranking.unlocated")}{" "}
          <span className="font-medium tabular-nums text-foreground">
            {i18n.formatNumber(unlocated)}
          </span>
        </span>
        <span>
          {i18n.t("console.apiRequests.ranking.overseas")}{" "}
          <span className="font-medium tabular-nums text-foreground">
            {i18n.formatNumber(overseas)}
          </span>
        </span>
      </div>
    </Panel>
  );
}