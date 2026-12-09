import type { VerificationRecordItem, VerificationRecordPageResponse } from "@brainid/api-client";
import { Search01Icon, Delete02Icon, Download01Icon } from "@hugeicons/core-free-icons";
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
  ToggleGroup,
  ToggleGroupItem,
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
import { verificationRecordsApi } from "../../../lib/verification-records";
import { formatLogTime, optional, saveCsv } from "../../logs/model";

const CHANNELS = [
  { key: "console.logs.common.all", value: "" },
  { key: "console.verificationRecords.channel.sms", value: "sms" },
  { key: "console.verificationRecords.channel.email", value: "email" }
] as const;
const STATUSES = [
  { key: "console.logs.common.all", value: "" },
  { key: "console.verificationRecords.status.sent", value: "sent" },
  { key: "console.verificationRecords.status.verified", value: "verified" },
  { key: "console.verificationRecords.status.failed", value: "failed" }
] as const;
const BUSINESSES = [
  "", "sms_login", "sms_bind", "sms_change", "sms_change_password", "sms_recover",
  "email_login", "email_bind", "email_change", "email_change_password", "email_recover"
] as const;
const SORTS = [
  { key: "console.verificationRecords.sort.recent", value: "recent" },
  { key: "console.verificationRecords.sort.verified", value: "verified" },
  { key: "console.verificationRecords.sort.attempts", value: "attempts" }
] as const;

interface Filters {
  id: string;
  requestIp: string;
  recipient: string;
  code: string;
  channel: string;
  status: string;
  business: string;
  sort: string;
}

const EMPTY: Filters = {
  id: "", requestIp: "", recipient: "", code: "",
  channel: "", status: "", business: "", sort: "recent"
};

export function VerificationRecordsPage() {
  useLocale();
  const [draft, setDraft] = useState<Filters>(EMPTY);
  const [filters, setFilters] = useState<Filters>(EMPTY);
  const [page, setPage] = useState(1);
  const [size, setSize] = useState(20);
  const [data, setData] = useState<VerificationRecordPageResponse | null>(null);
  const [selected, setSelected] = useState<Set<string>>(new Set());
  const [pending, setPending] = useState<VerificationRecordItem | "batch" | null>(null);
  const [nonce, setNonce] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(false);

  useEffect(() => {
    let active = true;
    setLoading(true);
    verificationRecordsApi
      .getVerificationRecords({
        id: optional(filters.id),
        requestIp: optional(filters.requestIp),
        recipient: optional(filters.recipient),
        code: optional(filters.code),
        channel: optional(filters.channel),
        status: optional(filters.status),
        business: optional(filters.business),
        sort: filters.sort as never,
        page,
        size
      })
      .then((response) => {
        if (active) {
          setData(response.data);
          setError(false);
        }
      })
      .catch(() => active && setError(true))
      .finally(() => active && setLoading(false));
    return () => { active = false; };
  }, [filters, page, size, nonce]);

  const items = data?.items ?? [];
  const total = Number(data?.total ?? 0);
  useEffect(() => {
    const pages = Math.max(1, Math.ceil(total / size));
    if (page > pages) setPage(pages);
  }, [total, size, page]);

  function apply() {
    setFilters(draft);
    setPage(1);
    setSelected(new Set());
  }

  function reset() {
    setDraft(EMPTY);
    setFilters(EMPTY);
    setPage(1);
    setSelected(new Set());
  }

  async function remove() {
    const ids = pending === "batch" ? [...selected] : pending === null ? [] : [pending.id];
    setPending(null);
    if (ids.length === 0) return;
    try {
      await verificationRecordsApi.deleteVerificationRecords({
        verificationRecordIdsRequest: { ids }
      });
      setSelected(new Set());
      setNonce((value) => value + 1);
      toast.success(i18n.t("console.verificationRecords.messages.deleted"));
    } catch {
      toast.error(i18n.t("console.verificationRecords.messages.deleteFailed"));
    }
  }

  async function exportCsv() {
    try {
      const response = await verificationRecordsApi.exportVerificationRecords({
        id: optional(filters.id),
        requestIp: optional(filters.requestIp),
        recipient: optional(filters.recipient),
        code: optional(filters.code),
        channel: optional(filters.channel),
        status: optional(filters.status),
        business: optional(filters.business),
        sort: filters.sort as never
      }, { responseType: "blob" });
      saveCsv(response.data, `verification-records-${Date.now()}.csv`);
      toast.success(i18n.t("console.logs.common.exported"));
    } catch {
      toast.error(i18n.t("console.logs.common.exportFailed"));
    }
  }

  function toggle(id: string) {
    setSelected((previous) => {
      const next = new Set(previous);
      if (next.has(id)) next.delete(id); else next.add(id);
      return next;
    });
  }

  const allSelected = items.length > 0 && items.every((item) => selected.has(item.id));

  return (
    <MgtPage title={i18n.t("console.verificationRecords.title")}>
      <div className="flex flex-col gap-4">
        <form className="flex flex-col gap-3" onSubmit={(event) => { event.preventDefault(); apply(); }}>
          <div className="flex flex-wrap items-center gap-x-6 gap-y-3">
            {([["id", "console.verificationRecords.filters.id"],
              ["requestIp", "console.verificationRecords.filters.requestIp"],
              ["recipient", "console.verificationRecords.filters.recipient"],
              ["code", "console.verificationRecords.filters.code"]] as const).map(([field, label]) => (
              <label className="flex items-center gap-2" key={field}>
                <FilterLabel>{i18n.t(label)}:</FilterLabel>
                <Input
                  className="h-9 w-44"
                  value={draft[field]}
                  onChange={(event) => setDraft({ ...draft, [field]: event.target.value })}
                />
              </label>
            ))}
            <Button size="sm" type="submit">
              <HugeiconsIcon data-icon="inline-start" icon={Search01Icon} />
              {i18n.t("console.logs.common.search")}
            </Button>
          </div>
          {([["channel", CHANNELS], ["status", STATUSES]] as const).map(([field, options]) => (
            <div className="flex flex-wrap items-center gap-2" key={field}>
              <FilterLabel>{i18n.t(`console.verificationRecords.filters.${field}`)}:</FilterLabel>
              <ToggleGroup
                aria-label={i18n.t(`console.verificationRecords.filters.${field}`)}
                deselectable={false}
                value={[draft[field]]}
                onValueChange={(values) => setDraft({ ...draft, [field]: values[0] ?? "" })}
              >
                {options.map((option) => (
                  <ToggleGroupItem key={option.value || "all"} size="sm" value={option.value}>
                    {i18n.t(option.key)}
                  </ToggleGroupItem>
                ))}
              </ToggleGroup>
            </div>
          ))}
          <div className="flex flex-wrap items-center gap-2">
            <FilterLabel>{i18n.t("console.verificationRecords.filters.business")}:</FilterLabel>
            <ToggleGroup
              aria-label={i18n.t("console.verificationRecords.filters.business")}
              className="flex-wrap"
              deselectable={false}
              value={[draft.business]}
              onValueChange={(values) => setDraft({ ...draft, business: values[0] ?? "" })}
            >
              {BUSINESSES.map((value) => (
                <ToggleGroupItem key={value || "all"} size="sm" value={value}>
                  {value === ""
                    ? i18n.t("console.logs.common.all")
                    : i18n.t(`console.verificationRecords.businesses.${value}`)}
                </ToggleGroupItem>
              ))}
            </ToggleGroup>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <FilterLabel>{i18n.t("console.verificationRecords.filters.sort")}:</FilterLabel>
            <ToggleGroup
              aria-label={i18n.t("console.verificationRecords.filters.sort")}
              deselectable={false}
              value={[draft.sort]}
              onValueChange={(values) => setDraft({ ...draft, sort: values[0] ?? "recent" })}
            >
              {SORTS.map((option) => (
                <ToggleGroupItem key={option.value} size="sm" value={option.value}>
                  {i18n.t(option.key)}
                </ToggleGroupItem>
              ))}
            </ToggleGroup>
          </div>
        </form>

        <div className="flex flex-wrap items-center gap-2">
          <Button disabled={items.length === 0} size="sm" type="button" variant="secondary" onClick={() => void exportCsv()}>
            <HugeiconsIcon data-icon="inline-start" icon={Download01Icon} />
            {i18n.t("console.logs.common.export")}
          </Button>
          <Button
            disabled={selected.size === 0}
            size="sm"
            type="button"
            variant="destructive"
            onClick={() => setPending("batch")}
          >
            <HugeiconsIcon data-icon="inline-start" icon={Delete02Icon} />
            {i18n.t("console.verificationRecords.actions.batchDelete")}
          </Button>
          <Button size="sm" type="button" variant="outline" onClick={reset}>
            {i18n.t("console.logs.common.reset")}
          </Button>
        </div>

        {error ? (
          <div className="flex flex-col items-center gap-3 rounded-xl border border-dashed border-border bg-card/60 px-6 py-12 text-center">
            <p className="text-sm text-muted-foreground">{i18n.t("console.logs.common.loadFailed")}</p>
            <Button size="sm" type="button" variant="outline" onClick={() => setNonce((v) => v + 1)}>
              {i18n.t("console.logs.common.retry")}
            </Button>
          </div>
        ) : (
          <div className="overflow-hidden rounded-xl border border-border bg-card">
            <div className="overflow-x-auto">
              <Table>
                <TableHeader>
                  <TableRow className="bg-muted/40 hover:bg-muted/40">
                    <TableHead className="w-10">
                      <input
                        aria-label={i18n.t("console.verificationRecords.table.selectAll")}
                        checked={allSelected}
                        className="size-4 accent-primary"
                        type="checkbox"
                        onChange={() =>
                          setSelected(allSelected ? new Set() : new Set(items.map((item) => item.id)))}
                      />
                    </TableHead>
                    {["id", "requestIp", "channel", "sendProvider", "business", "recipient", "code",
                      "message", "status", "sentAt", "verifiedAt"].map((column) => (
                      <TableHead key={column}>
                        {i18n.t(`console.verificationRecords.table.${column}`)}
                      </TableHead>
                    ))}
                    <TableHead className="w-20">{i18n.t("console.verificationRecords.table.actions")}</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {items.length === 0 ? (
                    <TableRow>
                      <TableCell className="py-10 text-center text-muted-foreground" colSpan={13}>
                        {i18n.t("console.logs.common.empty")}
                      </TableCell>
                    </TableRow>
                  ) : (
                    items.map((item) => (
                      <TableRow key={item.id}>
                        <TableCell>
                          <input
                            aria-label={item.id}
                            checked={selected.has(item.id)}
                            className="size-4 accent-primary"
                            type="checkbox"
                            onChange={() => toggle(item.id)}
                          />
                        </TableCell>
                        <TableCell className="tabular-nums">{item.id}</TableCell>
                        <TableCell className="tabular-nums">{item.requestIp ?? "—"}</TableCell>
                        <TableCell className="whitespace-nowrap">
                          <span className={item.channel === "sms" ? "text-primary" : "text-success"}>
                            {item.channel === "sms"
                              ? i18n.t("console.verificationRecords.channel.sms")
                              : i18n.t("console.verificationRecords.channel.email")}
                          </span>
                        </TableCell>
                        <TableCell>{i18n.t(`console.verificationRecords.providers.${item.sendProvider}`)}</TableCell>
                        <TableCell className="whitespace-nowrap">
                          {i18n.t(`console.verificationRecords.businesses.${item.business}`)}
                        </TableCell>
                        <TableCell>{item.recipient}</TableCell>
                        <TableCell className="tabular-nums">{item.code}</TableCell>
                        <TableCell className="max-w-56 truncate text-muted-foreground" title={item.message ?? undefined}>
                          {item.message ?? "—"}
                        </TableCell>
                        <TableCell className="whitespace-nowrap">
                          {item.status === "verified" ? (
                            <Badge variant="success">
                              {i18n.t("console.verificationRecords.status.verified")} ({item.attempts})
                            </Badge>
                          ) : item.status === "failed" ? (
                            <Badge variant="destructive">
                              {i18n.t("console.verificationRecords.status.failed")} ({item.attempts})
                            </Badge>
                          ) : (
                            <Badge variant="secondary">{i18n.t("console.verificationRecords.status.sent")}</Badge>
                          )}
                        </TableCell>
                        <TableCell className="whitespace-nowrap text-muted-foreground">
                          {item.sentAt === null || item.sentAt === undefined
                            ? "—"
                            : formatLogTime(item.sentAt)}
                        </TableCell>
                        <TableCell className="whitespace-nowrap text-muted-foreground">
                          {item.verifiedAt === null || item.verifiedAt === undefined
                            ? "—"
                            : formatLogTime(item.verifiedAt)}
                        </TableCell>
                        <TableCell>
                          <RowAction variant="link-destructive" onClick={() => setPending(item)}>
                            {i18n.t("console.verificationRecords.actions.delete")}
                          </RowAction>
                        </TableCell>
                      </TableRow>
                    ))
                  )}
                </TableBody>
              </Table>
            </div>
            <Pagination
              loading={loading}
              page={page}
              size={size}
              total={total}
              onPage={setPage}
              onSize={(next) => { setSize(next); setPage(1); }}
            />
          </div>
        )}
      </div>

      <ConfirmDialog
        cancelLabel={i18n.t("console.logs.common.reset")}
        confirmLabel={i18n.t("console.verificationRecords.actions.delete")}
        message={i18n.t("console.verificationRecords.messages.deleteMessage", {
          count: i18n.formatNumber(pending === "batch" ? selected.size : 1)
        })}
        open={pending !== null}
        title={i18n.t("console.verificationRecords.messages.deleteTitle")}
        onConfirm={() => void remove()}
        onOpenChange={(open) => { if (!open) setPending(null); }}
      />
    </MgtPage>
  );
}