import type { ApiRequestLogItem } from "@brainid/api-client";
import {
  Analytics01Icon,
  Copy01Icon,
  Delete02Icon,
  Download01Icon,
  RefreshCwIcon
} from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import { Button, toast } from "@brainid/share-ui";
import { useNavigate } from "@tanstack/react-router";
import { useState } from "react";

import { MgtPage } from "../../../components/mgt-page";
import { useLocale } from "../../../hooks/use-locale";
import { i18n } from "../../../i18n";
import { monitorApi } from "../../../lib/monitor";
import { ConfirmDialog } from "./components/confirm-dialog";
import { LogDetailDialog } from "./components/log-detail-dialog";
import { LogsSkeleton } from "./components/logs-skeleton";
import { LogsTable } from "./components/logs-table";
import { Pagination } from "../../../components/pagination";
import { SearchPanel } from "./components/search-panel";
import { useApiRequestLogs } from "./hooks/use-api-request-logs";
import {
  copyAllText,
  copyText,
  EMPTY_FORM,
  filterBody,
  hasFormFilter
} from "./model";
import type { LogForm, LogSort } from "./model";

type PendingDelete =
  | { ids: string[]; kind: "single" | "batch" }
  | { kind: "range" }
  | null;

export function ApiRequestMonitorPage() {
  useLocale();
  const navigate = useNavigate();
  const [form, setForm] = useState<LogForm>(EMPTY_FORM);
  const [applied, setApplied] = useState<LogForm>(EMPTY_FORM);
  const [sort, setSort] = useState<LogSort>("default");
  const [page, setPage] = useState(1);
  const [size, setSize] = useState(20);
  const [selected, setSelected] = useState<Set<string>>(new Set());
  const [detail, setDetail] = useState<ApiRequestLogItem | null>(null);
  const [pending, setPending] = useState<PendingDelete>(null);
  const [busy, setBusy] = useState(false);
  const [exporting, setExporting] = useState(false);
  const { data, error, loading, reload } = useApiRequestLogs({ form: applied, page, size, sort });

  const items = data?.items ?? [];
  const total = Number(data?.total ?? 0);
  const rangeEnabled = hasFormFilter(applied);

  function submit() {
    if (form.requestId.trim() !== "" && !/^\d+$/.test(form.requestId.trim())) {
      toast.error(i18n.t("console.apiRequestMonitor.messages.invalidRequestId"));
      return;
    }
    if (form.status.trim() !== "") {
      const status = Number(form.status.trim());
      if (!/^\d+$/.test(form.status.trim()) || status < 100 || status > 599) {
        toast.error(i18n.t("console.apiRequestMonitor.messages.invalidStatus"));
        return;
      }
    }
    if (form.from !== "" && form.to !== "" && form.from > form.to) {
      toast.error(i18n.t("console.apiRequestMonitor.messages.invalidRange"));
      return;
    }
    setApplied({ ...form });
    setPage(1);
    setSelected(new Set());
  }

  function reset() {
    setForm(EMPTY_FORM);
    setApplied(EMPTY_FORM);
    setSort("default");
    setPage(1);
    setSelected(new Set());
    setDetail(null);
  }

  function changeSort(next: LogSort) {
    setSort(next);
    setPage(1);
  }

  function toggle(id: string) {
    setSelected((previous) => {
      const next = new Set(previous);
      if (next.has(id)) {
        next.delete(id);
      } else {
        next.add(id);
      }
      return next;
    });
  }

  function toggleAll() {
    setSelected((previous) =>
      items.every((item) => previous.has(item.id))
        ? new Set()
        : new Set(items.map((item) => item.id))
    );
  }

  async function copyToClipboard(text: string, count: number) {
    try {
      await navigator.clipboard.writeText(text);
      toast.success(i18n.t("console.apiRequestMonitor.messages.copied", { count }));
    } catch {
      toast.error(i18n.t("console.apiRequestMonitor.messages.copyFailed"));
    }
  }

  async function confirmDelete() {
    if (!pending) {
      return;
    }
    setBusy(true);
    try {
      const response =
        pending.kind === "range"
          ? await monitorApi.deleteApiRequestLogRange({
              apiRequestLogFilterRequest: filterBody(applied)
            })
          : await monitorApi.deleteApiRequestLogs({
              apiRequestLogIdsRequest: { ids: pending.ids }
            });
      const deleted = Number(response.data.deleted);
      toast.success(i18n.t("console.apiRequestMonitor.messages.deleted", { count: deleted }));
      setPending(null);
      setSelected(new Set());
      if (items.length > 0 && deleted >= items.length && page > 1) {
        setPage(page - 1);
      } else {
        reload();
      }
    } catch {
      toast.error(i18n.t("console.apiRequestMonitor.messages.deleteFailed"));
    } finally {
      setBusy(false);
    }
  }

  async function exportCsv() {
    setExporting(true);
    try {
      const response = await monitorApi.exportApiRequestLogs(filterBody(applied), {
        responseType: "blob"
      });
      const payload: unknown = response.data;
      const blob =
        payload instanceof Blob
          ? payload
          : new Blob([String(payload)], { type: "text/csv;charset=utf-8" });
      const url = URL.createObjectURL(blob);
      const link = document.createElement("a");
      link.href = url;
      link.download = `api-requests-${Date.now()}.csv`;
      link.click();
      window.setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch {
      toast.error(i18n.t("console.apiRequestMonitor.messages.exportFailed"));
    } finally {
      setExporting(false);
    }
  }

  return (
    <MgtPage title={i18n.t("console.apiRequestMonitor.title")}>
      <div className="flex flex-col gap-4">
        <SearchPanel
          form={form}
          onChange={setForm}
          onSortChange={changeSort}
          onSubmit={submit}
          sort={sort}
        />

        {error ? (
          <div className="flex flex-col items-center justify-center gap-3 rounded-xl border border-dashed border-border bg-card/60 px-6 py-16 text-center">
            <p className="text-sm text-muted-foreground">
              {i18n.t("console.apiRequestMonitor.error")}
            </p>
            <Button size="sm" type="button" variant="outline" onClick={reload}>
              {i18n.t("console.apiRequestMonitor.retry")}
            </Button>
          </div>
        ) : loading && data === null ? (
          <LogsSkeleton />
        ) : (
          <section className="flex flex-col rounded-xl border border-border bg-card text-card-foreground shadow-sm">
            <div className="flex flex-wrap items-center gap-2 border-b border-border p-4">
              <Button
                disabled={items.length === 0}
                size="sm"
                type="button"
                onClick={() => void copyToClipboard(copyAllText(items), items.length)}
              >
                <HugeiconsIcon icon={Copy01Icon} size={15} strokeWidth={1.8} />
                {i18n.t("console.apiRequestMonitor.actions.copyAll")}
              </Button>
              <Button
                disabled={selected.size === 0}
                size="sm"
                type="button"
                variant="destructive"
                onClick={() => setPending({ ids: [...selected], kind: "batch" })}
              >
                <HugeiconsIcon icon={Delete02Icon} size={15} strokeWidth={1.8} />
                {i18n.t("console.apiRequestMonitor.actions.batchDelete")}
              </Button>
              <Button
                disabled={!rangeEnabled}
                size="sm"
                title={
                  rangeEnabled
                    ? undefined
                    : i18n.t("console.apiRequestMonitor.messages.rangeFilterRequired")
                }
                type="button"
                variant="destructive"
                onClick={() => setPending({ kind: "range" })}
              >
                <HugeiconsIcon icon={Delete02Icon} size={15} strokeWidth={1.8} />
                {i18n.t("console.apiRequestMonitor.actions.rangeDelete")}
              </Button>
              <Button
                disabled={exporting}
                size="sm"
                type="button"
                variant="outline"
                onClick={() => void exportCsv()}
              >
                <HugeiconsIcon
                  className="text-warning"
                  icon={Download01Icon}
                  size={15}
                  strokeWidth={1.8}
                />
                {i18n.t("console.apiRequestMonitor.actions.export")}
              </Button>
              <Button
                size="sm"
                type="button"
                variant="outline"
                onClick={() => void navigate({ to: "/monitor/api-requests" })}
              >
                <HugeiconsIcon
                  className="text-success"
                  icon={Analytics01Icon}
                  size={15}
                  strokeWidth={1.8}
                />
                {i18n.t("console.apiRequestMonitor.actions.statistics")}
              </Button>
              <Button size="sm" type="button" variant="outline" onClick={reset}>
                <HugeiconsIcon icon={RefreshCwIcon} size={15} strokeWidth={1.8} />
                {i18n.t("console.apiRequestMonitor.actions.reset")}
              </Button>
              <span className="ml-auto text-xs text-muted-foreground tabular-nums">
                {selected.size > 0
                  ? i18n.t("console.apiRequestMonitor.table.selected", { count: selected.size })
                  : i18n.t("console.apiRequestMonitor.table.total", {
                      count: i18n.formatNumber(total)
                    })}
              </span>
            </div>
            <div className={loading ? "opacity-60 transition-opacity" : "transition-opacity"}>
              <LogsTable
                items={items}
                selected={selected}
                onCopy={(item) => void copyToClipboard(copyText(item), 1)}
                onDelete={(item) => setPending({ ids: [item.id], kind: "single" })}
                onDetail={setDetail}
                onToggle={toggle}
                onToggleAll={toggleAll}
              />
            </div>
            <Pagination
              loading={loading}
              onPage={setPage}
              onSize={(nextSize) => {
                setSize(nextSize);
                setPage(1);
              }}
              page={page}
              size={size}
              total={total}
            />
          </section>
        )}
      </div>

      {detail ? (
        <LogDetailDialog
          item={detail}
          onClose={() => setDetail(null)}
          onCopy={(item) => void copyToClipboard(copyText(item), 1)}
        />
      ) : null}

      {pending ? (
        <ConfirmDialog
          busy={busy}
          message={
            pending.kind === "range"
              ? i18n.t("console.apiRequestMonitor.confirm.rangeMessage")
              : i18n.t("console.apiRequestMonitor.confirm.deleteMessage", {
                  count: pending.ids.length
                })
          }
          title={
            pending.kind === "range"
              ? i18n.t("console.apiRequestMonitor.confirm.rangeTitle")
              : i18n.t("console.apiRequestMonitor.confirm.deleteTitle")
          }
          onCancel={() => setPending(null)}
          onConfirm={() => void confirmDelete()}
        />
      ) : null}
    </MgtPage>
  );
}