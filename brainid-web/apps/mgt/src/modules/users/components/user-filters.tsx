import { Search01Icon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import { Button, Input, ToggleGroup, ToggleGroupItem } from "@brainid/share-ui";

import { FilterLabel } from "../../../components/filter-label";
import { i18n } from "../../../i18n";
import type { DepartmentScope, SortOption, SourceFilter, StatusFilter, UserFilters } from "../model";

const STATUS_OPTIONS: readonly { labelKey: string; value: StatusFilter }[] = [
  { labelKey: "console.users.filters.statusAll", value: "all" },
  { labelKey: "console.users.filters.statusActive", value: "active" },
  { labelKey: "console.users.filters.statusDisabled", value: "disabled" }
];

const SOURCE_OPTIONS: readonly { labelKey: string; value: SourceFilter }[] = [
  { labelKey: "console.users.filters.sourceAll", value: "all" },
  { labelKey: "console.users.filters.sourceBackend", value: "backend" },
  { labelKey: "console.users.filters.sourceSync", value: "sync" }
];

const SCOPE_OPTIONS: readonly { labelKey: string; value: DepartmentScope }[] = [
  { labelKey: "console.users.filters.scopeSubtree", value: "subtree" },
  { labelKey: "console.users.filters.scopeOwn", value: "own" }
];

const SORT_OPTIONS: readonly { labelKey: string; value: SortOption }[] = [
  { labelKey: "console.users.filters.sortRecentCreated", value: "recent_created" },
  { labelKey: "console.users.filters.sortRecentLogin", value: "recent_login" },
  { labelKey: "console.users.filters.sortLoginCount", value: "login_count" }
];

export function UserFiltersBar({
  draft,
  onChange,
  onSearch
}: Readonly<{
  draft: UserFilters;
  onChange: (draft: UserFilters) => void;
  onSearch: () => void;
}>) {
  return (
    <form
      className="flex flex-col gap-4"
      onSubmit={(event) => {
        event.preventDefault();
        onSearch();
      }}
    >
      <div className="flex flex-wrap items-center gap-x-6 gap-y-3">
        <label className="flex items-center gap-2">
          <FilterLabel>{i18n.t("console.users.filters.id")}:</FilterLabel>
          <Input
            className="h-9 w-44"
            placeholder={i18n.t("console.users.filters.idPlaceholder")}
            value={draft.id}
            onChange={(event) => onChange({ ...draft, id: event.target.value })}
          />
        </label>
        <label className="flex items-center gap-2">
          <FilterLabel>{i18n.t("console.users.filters.name")}:</FilterLabel>
          <Input
            className="h-9 w-44"
            placeholder={i18n.t("console.users.filters.namePlaceholder")}
            value={draft.name}
            onChange={(event) => onChange({ ...draft, name: event.target.value })}
          />
        </label>
        <label className="flex items-center gap-2">
          <FilterLabel>{i18n.t("console.users.filters.phone")}:</FilterLabel>
          <Input
            className="h-9 w-44"
            placeholder={i18n.t("console.users.filters.phonePlaceholder")}
            value={draft.phone}
            onChange={(event) => onChange({ ...draft, phone: event.target.value })}
          />
        </label>
      </div>
      <div className="flex flex-wrap items-center gap-x-6 gap-y-3">
        <label className="flex items-center gap-2">
          <FilterLabel>{i18n.t("console.users.filters.email")}:</FilterLabel>
          <Input
            className="h-9 w-60"
            placeholder={i18n.t("console.users.filters.emailPlaceholder")}
            value={draft.email}
            onChange={(event) => onChange({ ...draft, email: event.target.value })}
          />
        </label>
        <Button size="sm" type="submit">
          <HugeiconsIcon data-icon="inline-start" icon={Search01Icon} />
          {i18n.t("console.users.filters.search")}
        </Button>
      </div>
      <div className="flex flex-wrap items-center gap-x-6 gap-y-3">
        <div className="flex items-center gap-2">
          <FilterLabel>{i18n.t("console.users.filters.status")}:</FilterLabel>
          <ToggleGroup
            aria-label={i18n.t("console.users.filters.status")}
            deselectable={false}
            value={[draft.status]}
            onValueChange={(values) =>
              onChange({ ...draft, status: (values[0] as StatusFilter | undefined) ?? "all" })}
          >
            {STATUS_OPTIONS.map((option) => (
              <ToggleGroupItem key={option.value} size="sm" value={option.value}>
                {i18n.t(option.labelKey)}
              </ToggleGroupItem>
            ))}
          </ToggleGroup>
        </div>
        <div className="flex items-center gap-2">
          <FilterLabel>{i18n.t("console.users.filters.source")}:</FilterLabel>
          <ToggleGroup
            aria-label={i18n.t("console.users.filters.source")}
            deselectable={false}
            value={[draft.source]}
            onValueChange={(values) =>
              onChange({ ...draft, source: (values[0] as SourceFilter | undefined) ?? "all" })}
          >
            {SOURCE_OPTIONS.map((option) => (
              <ToggleGroupItem key={option.value} size="sm" value={option.value}>
                {i18n.t(option.labelKey)}
              </ToggleGroupItem>
            ))}
          </ToggleGroup>
        </div>
      </div>
      <div className="flex flex-wrap items-center gap-x-6 gap-y-3">
        <div className="flex items-center gap-2">
          <FilterLabel>{i18n.t("console.users.filters.departmentScope")}:</FilterLabel>
          <ToggleGroup
            aria-label={i18n.t("console.users.filters.departmentScope")}
            deselectable={false}
            value={[draft.departmentScope]}
            onValueChange={(values) =>
              onChange({
                ...draft,
                departmentScope: (values[0] as DepartmentScope | undefined) ?? "subtree"
              })}
          >
            {SCOPE_OPTIONS.map((option) => (
              <ToggleGroupItem key={option.value} size="sm" value={option.value}>
                {i18n.t(option.labelKey)}
              </ToggleGroupItem>
            ))}
          </ToggleGroup>
        </div>
        <div className="flex items-center gap-2">
          <FilterLabel>{i18n.t("console.users.filters.sort")}:</FilterLabel>
          <ToggleGroup
            aria-label={i18n.t("console.users.filters.sort")}
            deselectable={false}
            value={[draft.sort]}
            onValueChange={(values) =>
              onChange({ ...draft, sort: (values[0] as SortOption | undefined) ?? "recent_created" })}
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