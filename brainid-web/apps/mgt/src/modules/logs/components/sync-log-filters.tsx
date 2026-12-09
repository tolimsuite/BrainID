import { Search01Icon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import { Button, Input, ToggleGroup, ToggleGroupItem } from "@brainid/share-ui";

import { FilterLabel } from "../../../components/filter-label";
import { i18n } from "../../../i18n";
import type { SyncLogFilters } from "../model";

const PROVIDER_OPTIONS = [
  { labelKey: "console.logs.common.all", value: "" },
  { labelKey: "console.logs.channels.feishu", value: "feishu" },
  { labelKey: "console.logs.channels.dingtalk", value: "dingtalk" }
] as const;

const STATUS_OPTIONS = [
  { labelKey: "console.logs.common.all", value: "" },
  { labelKey: "console.logs.common.success", value: "success" },
  { labelKey: "console.logs.common.failure", value: "failure" }
] as const;

export function SyncLogFiltersBar({
  draft,
  onChange,
  onReset,
  onSearch
}: Readonly<{
  draft: SyncLogFilters;
  onChange: (draft: SyncLogFilters) => void;
  onReset: () => void;
  onSearch: () => void;
}>) {
  return (
    <form
      className="flex flex-col gap-3"
      onSubmit={(event) => {
        event.preventDefault();
        onSearch();
      }}
    >
      <div className="flex flex-wrap items-center gap-x-6 gap-y-3">
        <div className="flex items-center gap-2">
          <FilterLabel>{i18n.t("console.logs.sync.filters.provider")}:</FilterLabel>
          <ToggleGroup
            aria-label={i18n.t("console.logs.sync.filters.provider")}
            deselectable={false}
            value={[draft.provider]}
            onValueChange={(values) =>
              onChange({
                ...draft,
                provider: (values[0] as SyncLogFilters["provider"] | undefined) ?? ""
              })}
          >
            {PROVIDER_OPTIONS.map((option) => (
              <ToggleGroupItem key={option.value} size="sm" value={option.value}>
                {i18n.t(option.labelKey)}
              </ToggleGroupItem>
            ))}
          </ToggleGroup>
        </div>
        <div className="flex items-center gap-2">
          <FilterLabel>{i18n.t("console.logs.common.status")}:</FilterLabel>
          <ToggleGroup
            aria-label={i18n.t("console.logs.common.status")}
            deselectable={false}
            value={[draft.status]}
            onValueChange={(values) =>
              onChange({
                ...draft,
                status: (values[0] as SyncLogFilters["status"] | undefined) ?? ""
              })}
          >
            {STATUS_OPTIONS.map((option) => (
              <ToggleGroupItem key={option.value} size="sm" value={option.value}>
                {i18n.t(option.labelKey)}
              </ToggleGroupItem>
            ))}
          </ToggleGroup>
        </div>
        <label className="flex items-center gap-2">
          <FilterLabel>{i18n.t("console.logs.common.from")}:</FilterLabel>
          <Input
            className="h-9 w-40"
            type="date"
            value={draft.from}
            onChange={(event) => onChange({ ...draft, from: event.target.value })}
          />
        </label>
        <label className="flex items-center gap-2">
          <FilterLabel>{i18n.t("console.logs.common.to")}:</FilterLabel>
          <Input
            className="h-9 w-40"
            type="date"
            value={draft.to}
            onChange={(event) => onChange({ ...draft, to: event.target.value })}
          />
        </label>
        <Button size="sm" type="submit">
          <HugeiconsIcon data-icon="inline-start" icon={Search01Icon} />
          {i18n.t("console.logs.common.search")}
        </Button>
        <Button size="sm" type="button" variant="outline" onClick={onReset}>
          {i18n.t("console.logs.common.reset")}
        </Button>
      </div>
    </form>
  );
}