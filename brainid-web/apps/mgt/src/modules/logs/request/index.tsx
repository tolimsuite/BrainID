import { Button, toast } from "@brainid/share-ui";
import { useEffect, useState } from "react";

import { MgtPage } from "../../../components/mgt-page";
import { Pagination } from "../../../components/pagination";
import { useLocale } from "../../../hooks/use-locale";
import { i18n } from "../../../i18n";
import { monitorApi } from "../../../lib/monitor";
import { RequestLogFiltersBar } from "../components/request-log-filters";
import { RequestLogTable } from "../components/request-log-table";
import { LogToolbar } from "../components/log-toolbar";
import { useRequestLogs } from "../hooks/use-request-logs";
import type { RequestLogMode } from "../hooks/use-request-logs";
import { EMPTY_REQUEST_FILTERS, optional, rangeInvalid, saveCsv } from "../model";
import type { RequestLogFilters } from "../model";

export function RequestLogsPage({ mode }: Readonly<{ mode: RequestLogMode }>) {
  useLocale();
  const [draft, setDraft] = useState<RequestLogFilters>(EMPTY_REQUEST_FILTERS);
  const [filters, setFilters] = useState<RequestLogFilters>(EMPTY_REQUEST_FILTERS);
  const [page, setPage] = useState(1);
  const [size, setSize] = useState(20);
  const [exporting, setExporting] = useState(false);
  const { items, loading, error, total, reload } = useRequestLogs(mode, filters, page, size);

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
    setDraft(EMPTY_REQUEST_FILTERS);
    setFilters(EMPTY_REQUEST_FILTERS);
    setPage(1);
  }

  async function exportCsv() {
    setExporting(true);
    try {
      const response = await monitorApi.exportApiRequestLogs({
        from: optional(filters.from),
        ip: optional(filters.ip),
        path: optional(filters.path),
        status: filters.status === "" ? undefined : Number(filters.status),
        statusMin: mode === "exception" ? 400 : undefined,
        to: optional(filters.to)
      }, { responseType: "blob" });
      saveCsv(response.data, `${mode}-logs-${Date.now()}.csv`);
      toast.success(i18n.t("console.logs.common.exported"));
    } catch {
      toast.error(i18n.t("console.logs.common.exportFailed"));
    } finally {
      setExporting(false);
    }
  }

  return (
    <MgtPage title={i18n.t(`console.logs.${mode}.title`)}>
      <div className="flex flex-col gap-4">
        <RequestLogFiltersBar
          draft={draft}
          mode={mode}
          onChange={setDraft}
          onReset={reset}
          onSearch={applySearch}
        />
        <LogToolbar count={total} exporting={exporting} onExport={() => void exportCsv()} />
        {error ? (
          <div className="flex flex-col items-center justify-center gap-3 rounded-xl border border-dashed border-border bg-card/60 px-6 py-12 text-center">
            <p className="text-sm text-muted-foreground">
              {i18n.t("console.logs.common.loadFailed")}
            </p>
            <Button size="sm" type="button" variant="outline" onClick={reload}>
              {i18n.t("console.logs.common.retry")}
            </Button>
          </div>
        ) : (
          <div className="overflow-hidden rounded-xl border border-border bg-card">
            <div className={loading ? "opacity-60 transition-opacity" : "transition-opacity"}>
              <RequestLogTable items={items} mode={mode} />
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