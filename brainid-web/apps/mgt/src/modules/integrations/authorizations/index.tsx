import { Download01Icon, Search01Icon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import {
  Badge,
  Button,
  Input,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
  toast,
  ToggleGroup,
  ToggleGroupItem
} from "@brainid/share-ui";
import type { GetIntegrationAuthorizationsOutcomeEnum } from "@brainid/api-client";
import { useEffect, useState } from "react";

import { FilterLabel } from "../../../components/filter-label";
import { MgtPage } from "../../../components/mgt-page";
import { Pagination } from "../../../components/pagination";
import { useLocale } from "../../../hooks/use-locale";
import { i18n } from "../../../i18n";
import { integrationsApi } from "../../../lib/integrations";
import {
  formatLogTime,
  optional,
  providerLabel,
  rangeInvalid,
  reasonLabel,
  saveCsv
} from "../../logs/model";
import {
  EMPTY_EXTERNAL_AUTHORIZATION_FILTERS,
  useExternalAuthorizations
} from "./hooks/use-external-authorizations";
import type { ExternalAuthorizationFilters } from "./hooks/use-external-authorizations";

const PROVIDER_OPTIONS = [
  { labelKey: "console.logs.common.all", value: "" },
  { labelKey: "console.logs.channels.feishu", value: "feishu" },
  { labelKey: "console.logs.channels.dingtalk", value: "dingtalk" }
] as const;

const OUTCOME_OPTIONS = [
  { labelKey: "console.logs.common.all", value: "" },
  { labelKey: "console.logs.common.success", value: "success" },
  { labelKey: "console.logs.common.failure", value: "failure" }
] as const;

export function IntegrationAuthorizationsPage() {
  useLocale();
  const [draft, setDraft] = useState<ExternalAuthorizationFilters>(
    EMPTY_EXTERNAL_AUTHORIZATION_FILTERS
  );
  const [filters, setFilters] = useState<ExternalAuthorizationFilters>(
    EMPTY_EXTERNAL_AUTHORIZATION_FILTERS
  );
  const [page, setPage] = useState(1);
  const [size, setSize] = useState(20);
  const [exporting, setExporting] = useState(false);
  const { items, loading, error, total, reload } = useExternalAuthorizations(filters, page, size);

  useEffect(() => {
    const pages = Math.max(1, Math.ceil(total / size));
    if (page > pages) {
      setPage(pages);
    }
  }, [total, size, page]);

  function applySearch() {
    if (rangeInvalid(draft.from, draft.to)) {
      toast.error(i18n.t("console.logs.common.invalidRange"));
      return;
    }
    setFilters(draft);
    setPage(1);
  }

  function reset() {
    setDraft(EMPTY_EXTERNAL_AUTHORIZATION_FILTERS);
    setFilters(EMPTY_EXTERNAL_AUTHORIZATION_FILTERS);
    setPage(1);
  }

  async function exportCsv() {
    setExporting(true);
    try {
      const response = await integrationsApi.exportIntegrationAuthorizations({
        provider: optional(filters.provider),
        outcome: filters.outcome === ""
          ? undefined
          : (filters.outcome.toUpperCase() as GetIntegrationAuthorizationsOutcomeEnum),
        keyword: optional(filters.keyword),
        from: optional(filters.from),
        to: optional(filters.to)
      }, { responseType: "blob" });
      saveCsv(response.data, `integration-authorizations-${Date.now()}.csv`);
      toast.success(i18n.t("console.logs.common.exported"));
    } catch {
      toast.error(i18n.t("console.logs.common.exportFailed"));
    } finally {
      setExporting(false);
    }
  }

  return (
    <MgtPage title={i18n.t("console.integrationAuthorizations.title")}>
      <div className="flex flex-col gap-4">
        <form
          className="flex flex-col gap-3"
          onSubmit={(event) => {
            event.preventDefault();
            applySearch();
          }}
        >
          <div className="flex flex-wrap items-center gap-x-6 gap-y-3">
            <div className="flex items-center gap-2">
              <FilterLabel>
                {i18n.t("console.integrationAuthorizations.filters.provider")}:
              </FilterLabel>
              <ToggleGroup
                aria-label={i18n.t("console.integrationAuthorizations.filters.provider")}
                deselectable={false}
                value={[draft.provider]}
                onValueChange={(values) =>
                  setDraft({
                    ...draft,
                    provider: (values[0] as ExternalAuthorizationFilters["provider"] | undefined) ?? ""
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
              <FilterLabel>
                {i18n.t("console.integrationAuthorizations.filters.outcome")}:
              </FilterLabel>
              <ToggleGroup
                aria-label={i18n.t("console.integrationAuthorizations.filters.outcome")}
                deselectable={false}
                value={[draft.outcome]}
                onValueChange={(values) =>
                  setDraft({
                    ...draft,
                    outcome: (values[0] as ExternalAuthorizationFilters["outcome"] | undefined) ?? ""
                  })}
              >
                {OUTCOME_OPTIONS.map((option) => (
                  <ToggleGroupItem key={option.value} size="sm" value={option.value}>
                    {i18n.t(option.labelKey)}
                  </ToggleGroupItem>
                ))}
              </ToggleGroup>
            </div>
            <label className="flex items-center gap-2">
              <FilterLabel>{i18n.t("console.logs.common.keyword")}:</FilterLabel>
              <Input
                className="h-9 w-56"
                placeholder={i18n.t("console.integrationAuthorizations.filters.keywordPlaceholder")}
                value={draft.keyword}
                onChange={(event) => setDraft({ ...draft, keyword: event.target.value })}
              />
            </label>
            <label className="flex items-center gap-2">
              <FilterLabel>{i18n.t("console.logs.common.from")}:</FilterLabel>
              <Input
                className="h-9 w-40"
                type="date"
                value={draft.from}
                onChange={(event) => setDraft({ ...draft, from: event.target.value })}
              />
            </label>
            <label className="flex items-center gap-2">
              <FilterLabel>{i18n.t("console.logs.common.to")}:</FilterLabel>
              <Input
                className="h-9 w-40"
                type="date"
                value={draft.to}
                onChange={(event) => setDraft({ ...draft, to: event.target.value })}
              />
            </label>
            <Button size="sm" type="submit">
              <HugeiconsIcon data-icon="inline-start" icon={Search01Icon} />
              {i18n.t("console.logs.common.search")}
            </Button>
            <Button size="sm" type="button" variant="outline" onClick={reset}>
              {i18n.t("console.logs.common.reset")}
            </Button>
          </div>
        </form>

        <div className="flex flex-wrap items-center justify-between gap-2">
          <span className="text-sm text-muted-foreground">
            {i18n.t("console.integrationAuthorizations.count", {
              count: i18n.formatNumber(total)
            })}
          </span>
          <Button
            disabled={exporting}
            size="sm"
            type="button"
            variant="secondary"
            onClick={() => void exportCsv()}
          >
            <HugeiconsIcon data-icon="inline-start" icon={Download01Icon} />
            {i18n.t("console.logs.common.export")}
          </Button>
        </div>

        {error ? (
          <div className="flex flex-col items-center justify-center gap-3 rounded-xl border border-dashed border-border bg-card/60 px-6 py-12 text-center">
            <p className="text-sm text-muted-foreground">
              {i18n.t("console.integrationAuthorizations.messages.loadFailed")}
            </p>
            <Button size="sm" type="button" variant="outline" onClick={reload}>
              {i18n.t("console.logs.common.retry")}
            </Button>
          </div>
        ) : (
          <div className="overflow-hidden rounded-xl border border-border bg-card">
            <div className={loading ? "opacity-60 transition-opacity" : "transition-opacity"}>
              <div className="overflow-x-auto">
                <Table>
                  <TableHeader>
                    <TableRow className="bg-muted/40 hover:bg-muted/40">
                      <TableHead>{i18n.t("console.logs.common.time")}</TableHead>
                      <TableHead>{i18n.t("console.integrationAuthorizations.table.account")}</TableHead>
                      <TableHead>{i18n.t("console.integrationAuthorizations.table.provider")}</TableHead>
                      <TableHead>{i18n.t("console.logs.common.result")}</TableHead>
                      <TableHead>{i18n.t("console.integrationAuthorizations.table.reason")}</TableHead>
                      <TableHead>{i18n.t("console.logs.common.ip")}</TableHead>
                    </TableRow>
                  </TableHeader>
                  <TableBody>
                    {items.length === 0 ? (
                      <TableRow>
                        <TableCell className="py-10 text-center text-muted-foreground" colSpan={6}>
                          {i18n.t("console.integrationAuthorizations.table.empty")}
                        </TableCell>
                      </TableRow>
                    ) : (
                      items.map((item) => (
                        <TableRow key={item.id}>
                          <TableCell className="whitespace-nowrap text-muted-foreground">
                            {formatLogTime(item.occurredAt)}
                          </TableCell>
                          <TableCell>
                            {item.accountName ?? (
                              <span className="text-muted-foreground">
                                {i18n.t("console.integrationAuthorizations.unlinked")}
                              </span>
                            )}
                          </TableCell>
                          <TableCell>
                            {item.provider === null || item.provider === undefined
                              ? "—"
                              : providerLabel(item.provider)}
                          </TableCell>
                          <TableCell>
                            {item.outcome === "SUCCESS" ? (
                              <Badge variant="success">
                                {i18n.t("console.logs.common.success")}
                              </Badge>
                            ) : (
                              <Badge variant="destructive">
                                {i18n.t("console.logs.common.failure")}
                              </Badge>
                            )}
                          </TableCell>
                          <TableCell className="max-w-64 truncate text-muted-foreground"
                            title={item.reason ?? undefined}>
                            {reasonLabel(item.reason ?? null)}
                          </TableCell>
                          <TableCell className="tabular-nums">{item.clientIp ?? "—"}</TableCell>
                        </TableRow>
                      ))
                    )}
                  </TableBody>
                </Table>
              </div>
            </div>
            <Pagination
              loading={loading}
              page={page}
              size={size}
              total={total}
              onPage={setPage}
              onSize={(next) => {
                setSize(next);
                setPage(1);
              }}
            />
          </div>
        )}
      </div>
    </MgtPage>
  );
}