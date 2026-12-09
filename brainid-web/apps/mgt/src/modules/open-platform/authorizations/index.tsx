import type { AuthorizationRecordItem, GetAuthorizationsGrantTypeEnum } from "@brainid/api-client";
import { Download01Icon, Search01Icon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import {
  Badge,
  Button,
  Input,
  Select,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
  toast
} from "@brainid/share-ui";
import { useEffect, useState } from "react";

import { ConfirmDialog } from "../../../components/confirm-dialog";
import { FilterLabel } from "../../../components/filter-label";
import { MgtPage } from "../../../components/mgt-page";
import { Pagination } from "../../../components/pagination";
import { RowAction } from "../../../components/row-action";
import { useLocale } from "../../../hooks/use-locale";
import { i18n } from "../../../i18n";
import { openPlatformApi } from "../../../lib/open-platform";
import { useApplicationOptions } from "../../applications/access-control/hooks/use-application-options";
import { formatLogTime, optional, rangeInvalid } from "../../logs/model";
import {
  EMPTY_AUTHORIZATION_FILTERS,
  GRANT_TYPE_OPTIONS,
  useAuthorizations
} from "./hooks/use-authorizations";
import type { AuthorizationFilters } from "./hooks/use-authorizations";

const GRANT_KEYS: Record<string, string> = {
  authorization_code: "authorizationCode",
  client_credentials: "clientCredentials",
  refresh_token: "refreshToken",
  "urn:ietf:params:oauth:grant-type:device_code": "deviceCode",
  device_code: "deviceCode"
};

function grantLabel(value: string): string {
  const key = GRANT_KEYS[value];
  return key === undefined
    ? value
    : i18n.t(`console.openPlatform.authorizations.grants.${key}`);
}

function saveBlob(payload: unknown, filename: string) {
  const blob = payload instanceof Blob
    ? payload
    : new Blob([String(payload)], { type: "text/csv;charset=utf-8" });
  const url = URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = url;
  link.download = filename;
  link.click();
  window.setTimeout(() => URL.revokeObjectURL(url), 1000);
}

export function AuthorizationsPage() {
  useLocale();
  const { applications } = useApplicationOptions();
  const [draft, setDraft] = useState<AuthorizationFilters>(EMPTY_AUTHORIZATION_FILTERS);
  const [filters, setFilters] = useState<AuthorizationFilters>(EMPTY_AUTHORIZATION_FILTERS);
  const [page, setPage] = useState(1);
  const [size, setSize] = useState(20);
  const [exporting, setExporting] = useState(false);
  const [revoking, setRevoking] = useState<AuthorizationRecordItem | null>(null);
  const { items, loading, error, total, reload } = useAuthorizations(filters, page, size);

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
    setDraft(EMPTY_AUTHORIZATION_FILTERS);
    setFilters(EMPTY_AUTHORIZATION_FILTERS);
    setPage(1);
  }

  async function revoke() {
    if (revoking === null) {
      return;
    }
    const target = revoking;
    setRevoking(null);
    try {
      const response = await openPlatformApi.revokeAuthorizations({
        authorizationIdsRequest: { ids: [target.id] }
      });
      toast.success(i18n.t("console.openPlatform.authorizations.messages.revoked", {
        count: i18n.formatNumber(response.data.revoked)
      }));
      reload();
    } catch {
      toast.error(i18n.t("console.openPlatform.authorizations.messages.revokeFailed"));
    }
  }

  async function exportCsv() {
    setExporting(true);
    try {
      const response = await openPlatformApi.exportAuthorizations({
        applicationId: optional(filters.applicationId),
        keyword: optional(filters.keyword),
        grantType: optional(filters.grantType) as GetAuthorizationsGrantTypeEnum | undefined,
        from: optional(filters.from),
        to: optional(filters.to)
      }, { responseType: "blob" });
      saveBlob(response.data, `authorizations-${Date.now()}.csv`);
      toast.success(i18n.t("console.logs.common.exported"));
    } catch {
      toast.error(i18n.t("console.logs.common.exportFailed"));
    } finally {
      setExporting(false);
    }
  }

  return (
    <MgtPage title={i18n.t("console.openPlatform.authorizations.title")}>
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
              <FilterLabel>{i18n.t("console.openPlatform.authorizations.filters.application")}:</FilterLabel>
              <Select
                ariaLabel={i18n.t("console.openPlatform.authorizations.filters.application")}
                className="h-9 w-64"
                options={[
                  { label: i18n.t("console.openPlatform.authorizations.filters.applicationAll"), value: "" },
                  ...applications.map((application) => ({
                    label: `${application.name}（${application.clientId}）`,
                    value: application.id
                  }))
                ]}
                value={draft.applicationId}
                onValueChange={(value) => setDraft({ ...draft, applicationId: value })}
              />
            </div>
            <label className="flex items-center gap-2">
              <FilterLabel>{i18n.t("console.openPlatform.authorizations.filters.keyword")}:</FilterLabel>
              <Input
                className="h-9 w-56"
                placeholder={i18n.t("console.openPlatform.authorizations.filters.keywordPlaceholder")}
                value={draft.keyword}
                onChange={(event) => setDraft({ ...draft, keyword: event.target.value })}
              />
            </label>
            <div className="flex items-center gap-2">
              <FilterLabel>{i18n.t("console.openPlatform.authorizations.filters.grantType")}:</FilterLabel>
              <Select
                ariaLabel={i18n.t("console.openPlatform.authorizations.filters.grantType")}
                className="h-9 w-44"
                options={[
                  { label: i18n.t("console.logs.common.all"), value: "" },
                  ...GRANT_TYPE_OPTIONS.map((grantType) => ({
                    label: grantLabel(grantType),
                    value: grantType
                  }))
                ]}
                value={draft.grantType}
                onValueChange={(value) => setDraft({ ...draft, grantType: value })}
              />
            </div>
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
            {i18n.t("console.openPlatform.authorizations.count", {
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
              {i18n.t("console.openPlatform.authorizations.messages.loadFailed")}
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
                      <TableHead>{i18n.t("console.openPlatform.authorizations.table.application")}</TableHead>
                      <TableHead>{i18n.t("console.openPlatform.authorizations.table.principal")}</TableHead>
                      <TableHead>{i18n.t("console.openPlatform.authorizations.table.grantType")}</TableHead>
                      <TableHead>{i18n.t("console.openPlatform.authorizations.table.scopes")}</TableHead>
                      <TableHead>{i18n.t("console.logs.common.status")}</TableHead>
                      <TableHead>{i18n.t("console.openPlatform.authorizations.table.issuedAt")}</TableHead>
                      <TableHead>{i18n.t("console.openPlatform.authorizations.table.accessExpiresAt")}</TableHead>
                      <TableHead className="w-24">
                        {i18n.t("console.openPlatform.authorizations.table.actions")}
                      </TableHead>
                    </TableRow>
                  </TableHeader>
                  <TableBody>
                    {items.length === 0 ? (
                      <TableRow>
                        <TableCell className="py-10 text-center text-muted-foreground" colSpan={8}>
                          {i18n.t("console.openPlatform.authorizations.table.empty")}
                        </TableCell>
                      </TableRow>
                    ) : (
                      items.map((item) => (
                        <TableRow key={item.id}>
                          <TableCell>
                            <div className="flex flex-col">
                              <span className="font-medium">{item.applicationName ?? item.clientCode ?? "—"}</span>
                              <span className="text-xs text-muted-foreground">{item.clientCode ?? "—"}</span>
                            </div>
                          </TableCell>
                          <TableCell>
                            <div className="flex flex-col">
                              <span>{item.principalName ?? "—"}</span>
                              <span className="text-xs text-muted-foreground">{item.principalId ?? "—"}</span>
                            </div>
                          </TableCell>
                          <TableCell>{grantLabel(item.grantType)}</TableCell>
                          <TableCell>
                            <div className="flex max-w-52 flex-wrap gap-1">
                              {item.scopes.length === 0 ? (
                                <span className="text-muted-foreground">—</span>
                              ) : (
                                item.scopes.map((scope) => (
                                  <Badge key={scope} variant="secondary">{scope}</Badge>
                                ))
                              )}
                            </div>
                          </TableCell>
                          <TableCell>
                            {item.status === "active" ? (
                              <Badge variant="success">
                                {i18n.t("console.openPlatform.authorizations.status.active")}
                              </Badge>
                            ) : (
                              <Badge variant="secondary">
                                {i18n.t("console.openPlatform.authorizations.status.expired")}
                              </Badge>
                            )}
                          </TableCell>
                          <TableCell className="whitespace-nowrap text-muted-foreground">
                            {item.issuedAt === null || item.issuedAt === undefined
                              ? "—"
                              : formatLogTime(item.issuedAt)}
                          </TableCell>
                          <TableCell className="whitespace-nowrap text-muted-foreground">
                            {item.accessExpiresAt === null || item.accessExpiresAt === undefined
                              ? "—"
                              : formatLogTime(item.accessExpiresAt)}
                          </TableCell>
                          <TableCell>
                            <RowAction
                              variant="link-destructive"
                              onClick={() => setRevoking(item)}
                            >
                              {i18n.t("console.openPlatform.authorizations.actions.revoke")}
                            </RowAction>
                          </TableCell>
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

      <ConfirmDialog
        cancelLabel={i18n.t("console.openPlatform.authorizations.confirm.cancel")}
        confirmLabel={i18n.t("console.openPlatform.authorizations.confirm.confirm")}
        message={i18n.t("console.openPlatform.authorizations.confirm.message", {
          name: revoking?.applicationName ?? revoking?.clientCode ?? ""
        })}
        open={revoking !== null}
        title={i18n.t("console.openPlatform.authorizations.confirm.title")}
        onConfirm={() => void revoke()}
        onOpenChange={(open) => {
          if (!open) {
            setRevoking(null);
          }
        }}
      />
    </MgtPage>
  );
}