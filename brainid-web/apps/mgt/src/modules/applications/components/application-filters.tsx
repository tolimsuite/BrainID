import { Search01Icon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import { Button, Input, ToggleGroup, ToggleGroupItem } from "@brainid/share-ui";

import { FilterLabel } from "../../../components/filter-label";
import { i18n } from "../../../i18n";
import type {
  ApplicationFilters,
  AppSortOption,
  AppStatusFilter,
  PushFilter,
  VisibilityFilter
} from "../model";

const STATUS_OPTIONS: readonly { labelKey: string; value: AppStatusFilter }[] = [
  { labelKey: "console.applications.filters.statusAll", value: "all" },
  { labelKey: "console.applications.filters.statusActive", value: "active" },
  { labelKey: "console.applications.filters.statusDisabled", value: "disabled" }
];

const VISIBILITY_OPTIONS: readonly { labelKey: string; value: VisibilityFilter }[] = [
  { labelKey: "console.applications.filters.visibilityAll", value: "all" },
  { labelKey: "console.applications.filters.visibilityPublic", value: "public" },
  { labelKey: "console.applications.filters.visibilityPrivate", value: "private" }
];

const PUSH_OPTIONS: readonly { labelKey: string; value: PushFilter }[] = [
  { labelKey: "console.applications.filters.pushAll", value: "all" },
  { labelKey: "console.applications.filters.pushYes", value: "yes" },
  { labelKey: "console.applications.filters.pushNo", value: "no" }
];

const SORT_OPTIONS: readonly { labelKey: string; value: AppSortOption }[] = [
  { labelKey: "console.applications.filters.sortDefault", value: "default" },
  { labelKey: "console.applications.filters.sortLatest", value: "latest" },
  { labelKey: "console.applications.filters.sortEarliest", value: "earliest" },
  { labelKey: "console.applications.filters.sortStatus", value: "status" },
  { labelKey: "console.applications.filters.sortVisibility", value: "visibility" }
];

export function ApplicationFiltersBar({
  draft,
  onChange,
  onSearch
}: Readonly<{
  draft: ApplicationFilters;
  onChange: (draft: ApplicationFilters) => void;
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
          <FilterLabel>{i18n.t("console.applications.filters.id")}:</FilterLabel>
          <Input
            className="h-9 w-44"
            placeholder={i18n.t("console.applications.filters.idPlaceholder")}
            value={draft.id}
            onChange={(event) => onChange({ ...draft, id: event.target.value })}
          />
        </label>
        <label className="flex items-center gap-2">
          <FilterLabel>{i18n.t("console.applications.filters.clientId")}:</FilterLabel>
          <Input
            className="h-9 w-44"
            placeholder={i18n.t("console.applications.filters.clientIdPlaceholder")}
            value={draft.clientId}
            onChange={(event) => onChange({ ...draft, clientId: event.target.value })}
          />
        </label>
        <label className="flex items-center gap-2">
          <FilterLabel>{i18n.t("console.applications.filters.name")}:</FilterLabel>
          <Input
            className="h-9 w-44"
            placeholder={i18n.t("console.applications.filters.namePlaceholder")}
            value={draft.name}
            onChange={(event) => onChange({ ...draft, name: event.target.value })}
          />
        </label>
        <Button size="sm" type="submit">
          <HugeiconsIcon data-icon="inline-start" icon={Search01Icon} />
          {i18n.t("console.applications.filters.search")}
        </Button>
      </div>
      <div className="flex flex-wrap items-center gap-x-6 gap-y-3">
        <div className="flex items-center gap-2">
          <FilterLabel>{i18n.t("console.applications.filters.status")}:</FilterLabel>
          <ToggleGroup
            aria-label={i18n.t("console.applications.filters.status")}
            deselectable={false}
            value={[draft.status]}
            onValueChange={(values) =>
              onChange({ ...draft, status: (values[0] as AppStatusFilter | undefined) ?? "all" })}
          >
            {STATUS_OPTIONS.map((option) => (
              <ToggleGroupItem key={option.value} size="sm" value={option.value}>
                {i18n.t(option.labelKey)}
              </ToggleGroupItem>
            ))}
          </ToggleGroup>
        </div>
        <div className="flex items-center gap-2">
          <FilterLabel>{i18n.t("console.applications.filters.visibility")}:</FilterLabel>
          <ToggleGroup
            aria-label={i18n.t("console.applications.filters.visibility")}
            deselectable={false}
            value={[draft.visibility]}
            onValueChange={(values) =>
              onChange({
                ...draft,
                visibility: (values[0] as VisibilityFilter | undefined) ?? "all"
              })}
          >
            {VISIBILITY_OPTIONS.map((option) => (
              <ToggleGroupItem key={option.value} size="sm" value={option.value}>
                {i18n.t(option.labelKey)}
              </ToggleGroupItem>
            ))}
          </ToggleGroup>
        </div>
        <div className="flex items-center gap-2">
          <FilterLabel>{i18n.t("console.applications.filters.push")}:</FilterLabel>
          <ToggleGroup
            aria-label={i18n.t("console.applications.filters.push")}
            deselectable={false}
            value={[draft.push]}
            onValueChange={(values) =>
              onChange({ ...draft, push: (values[0] as PushFilter | undefined) ?? "all" })}
          >
            {PUSH_OPTIONS.map((option) => (
              <ToggleGroupItem key={option.value} size="sm" value={option.value}>
                {i18n.t(option.labelKey)}
              </ToggleGroupItem>
            ))}
          </ToggleGroup>
        </div>
      </div>
      <div className="flex flex-wrap items-center gap-x-6 gap-y-3">
        <div className="flex items-center gap-2">
          <FilterLabel>{i18n.t("console.applications.filters.sort")}:</FilterLabel>
          <ToggleGroup
            aria-label={i18n.t("console.applications.filters.sort")}
            deselectable={false}
            value={[draft.sort]}
            onValueChange={(values) =>
              onChange({ ...draft, sort: (values[0] as AppSortOption | undefined) ?? "default" })}
          >
            {SORT_OPTIONS.map((option) => (
              <ToggleGroupItem key={option.value} size="sm" value={option.value}>
                {i18n.t(option.labelKey)}
              </ToggleGroupItem>
            ))}
          </ToggleGroup>
        </div>
      </div>
    </form>
  );
}