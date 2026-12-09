import { Search01Icon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import { Button, Input, Select } from "@brainid/share-ui";

import { FilterLabel } from "../../../components/filter-label";
import { i18n } from "../../../i18n";
import { ACCESS_STATUSES, EXCEPTION_STATUSES } from "../model";
import type { RequestLogFilters } from "../model";
import type { RequestLogMode } from "../hooks/use-request-logs";

export function RequestLogFiltersBar({
  draft,
  mode,
  onChange,
  onReset,
  onSearch
}: Readonly<{
  draft: RequestLogFilters;
  mode: RequestLogMode;
  onChange: (draft: RequestLogFilters) => void;
  onReset: () => void;
  onSearch: () => void;
}>) {
  const statuses = mode === "exception" ? EXCEPTION_STATUSES : ACCESS_STATUSES;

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
          <FilterLabel>{i18n.t("console.logs.access.filters.path")}:</FilterLabel>
          <Input
            className="h-9 w-56"
            placeholder={i18n.t("console.logs.access.filters.pathPlaceholder")}
            value={draft.path}
            onChange={(event) => onChange({ ...draft, path: event.target.value })}
          />
        </label>
        <label className="flex items-center gap-2">
          <FilterLabel>{i18n.t("console.logs.common.ip")}:</FilterLabel>
          <Input
            className="h-9 w-40"
            placeholder={i18n.t("console.logs.access.filters.ipPlaceholder")}
            value={draft.ip}
            onChange={(event) => onChange({ ...draft, ip: event.target.value })}
          />
        </label>
        <div className="flex items-center gap-2">
          <FilterLabel>{i18n.t("console.logs.common.status")}:</FilterLabel>
          <Select
            ariaLabel={i18n.t("console.logs.common.status")}
            className="h-9 w-36"
            options={[
              { label: i18n.t("console.logs.common.all"), value: "" },
              ...statuses.map((status) => ({ label: status, value: status }))
            ]}
            value={draft.status}
            onValueChange={(value) => onChange({ ...draft, status: value })}
          />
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