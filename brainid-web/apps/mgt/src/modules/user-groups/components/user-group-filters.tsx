import { Search01Icon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import { Button, Input, ToggleGroup, ToggleGroupItem } from "@brainid/share-ui";

import { FilterLabel } from "../../../components/filter-label";
import { i18n } from "../../../i18n";
import type { GroupStatusFilter, UserGroupFilters } from "../model";

const STATUS_OPTIONS: readonly { labelKey: string; value: GroupStatusFilter }[] = [
  { labelKey: "console.userGroups.filters.statusAll", value: "all" },
  { labelKey: "console.userGroups.filters.statusNormal", value: "normal" },
  { labelKey: "console.userGroups.filters.statusDisabled", value: "disabled" }
];

export function UserGroupFiltersBar({
  draft,
  onChange,
  onSearch
}: Readonly<{
  draft: UserGroupFilters;
  onChange: (draft: UserGroupFilters) => void;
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
        <label className="flex items-center gap-2">
          <FilterLabel>{i18n.t("console.userGroups.filters.name")}:</FilterLabel>
          <Input
            className="h-9 w-44"
            placeholder={i18n.t("console.userGroups.filters.namePlaceholder")}
            value={draft.name}
            onChange={(event) => onChange({ ...draft, name: event.target.value })}
          />
        </label>
        <label className="flex items-center gap-2">
          <FilterLabel>{i18n.t("console.userGroups.filters.code")}:</FilterLabel>
          <Input
            className="h-9 w-44"
            placeholder={i18n.t("console.userGroups.filters.codePlaceholder")}
            value={draft.code}
            onChange={(event) => onChange({ ...draft, code: event.target.value })}
          />
        </label>
        <div className="flex items-center gap-2">
          <FilterLabel>{i18n.t("console.userGroups.filters.status")}:</FilterLabel>
          <ToggleGroup
            aria-label={i18n.t("console.userGroups.filters.status")}
            deselectable={false}
            value={[draft.status]}
            onValueChange={(values) =>
              onChange({
                ...draft,
                status: (values[0] as GroupStatusFilter | undefined) ?? "all"
              })}
          >
            {STATUS_OPTIONS.map((option) => (
              <ToggleGroupItem key={option.value} size="sm" value={option.value}>
                {i18n.t(option.labelKey)}
              </ToggleGroupItem>
            ))}
          </ToggleGroup>
        </div>
        <Button size="sm" type="submit">
          <HugeiconsIcon data-icon="inline-start" icon={Search01Icon} />
          {i18n.t("console.userGroups.filters.search")}
        </Button>
      </div>
    </form>
  );
}