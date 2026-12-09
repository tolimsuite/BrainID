import type { ApplicationNode } from "@brainid/api-client";
import { Button, toast } from "@brainid/share-ui";
import { useEffect, useState } from "react";

import { ConfirmDialog } from "../../components/confirm-dialog";
import { MgtPage } from "../../components/mgt-page";
import { Pagination } from "../../components/pagination";
import { useLocale } from "../../hooks/use-locale";
import { i18n } from "../../i18n";
import { appsApi } from "../../lib/applications";
import { ApplicationDetailDialog } from "./components/application-detail-dialog";
import { ApplicationFiltersBar } from "./components/application-filters";
import { ApplicationFormDialog } from "./components/application-form-dialog";
import { ApplicationTable } from "./components/application-table";
import { ApplicationToolbar } from "./components/application-toolbar";
import { useApplications } from "./hooks/use-applications";
import { DEFAULT_FILTERS } from "./model";
import type { ApplicationFilters } from "./model";

type ConfirmState =
  | { application: ApplicationNode; kind: "delete" }
  | { kind: "batchDelete" };

interface FormState {
  applicationId: string | null;
  mode: "create" | "edit";
}

export function ApplicationsPage() {
  useLocale();
  const [draft, setDraft] = useState<ApplicationFilters>(DEFAULT_FILTERS);
  const [filters, setFilters] = useState<ApplicationFilters>(DEFAULT_FILTERS);
  const [page, setPage] = useState(1);
  const [size, setSize] = useState(20);
  const [selected, setSelected] = useState<Set<string>>(new Set());
  const [form, setForm] = useState<FormState | null>(null);
  const [detailId, setDetailId] = useState<string | null>(null);
  const [confirm, setConfirm] = useState<ConfirmState | null>(null);
  const [togglingId, setTogglingId] = useState<string | null>(null);
  const { items, loading, error, total, reload } = useApplications(filters, page, size);

  useEffect(() => {
    const pages = Math.max(1, Math.ceil(total / size));
    if (page > pages) {
      setPage(pages);
    }
  }, [total, size, page]);

  const allSelected = items.length > 0 && items.every((app) => selected.has(app.id));
  const someSelected = !allSelected && items.some((app) => selected.has(app.id));

  function applySearch() {
    if (draft.id.trim() !== "" && !/^\d+$/.test(draft.id.trim())) {
      toast.error(i18n.t("console.applications.messages.invalidId"));
      return;
    }
    setFilters(draft);
    setPage(1);
    setSelected(new Set());
  }

  function reset() {
    setDraft(DEFAULT_FILTERS);
    setFilters(DEFAULT_FILTERS);
    setPage(1);
    setSelected(new Set());
  }

  function toggleSelect(id: string, isSelected: boolean) {
    setSelected((previous) => {
      const next = new Set(previous);
      if (isSelected) {
        next.add(id);
      } else {
        next.delete(id);
      }
      return next;
    });
  }

  function toggleSelectAll(isSelected: boolean) {
    setSelected(isSelected ? new Set(items.map((app) => app.id)) : new Set());
  }

  async function toggleStatus(application: ApplicationNode, active: boolean) {
    setTogglingId(application.id);
    try {
      await appsApi.updateApplicationStatus({
        applicationStatusRequest: { status: active ? "active" : "disabled" },
        id: application.id
      });
      toast.success(i18n.t("console.applications.messages.statusUpdated"));
      reload();
    } catch {
      toast.error(i18n.t("console.applications.messages.invalidId"));
      reload();
    } finally {
      setTogglingId(null);
    }
  }

  async function exportCsv() {
    try {
      const response = await appsApi.exportApplications({
        clientId: filters.clientId.trim() === "" ? undefined : filters.clientId.trim(),
        id: filters.id.trim() === "" ? undefined : filters.id.trim(),
        name: filters.name.trim() === "" ? undefined : filters.name.trim(),
        push: filters.push,
        sort: filters.sort,
        status: filters.status,
        visibility: filters.visibility
      });
      const blob = new Blob([response.data], { type: "text/csv;charset=utf-8" });
      const url = URL.createObjectURL(blob);
      const link = document.createElement("a");
      link.href = url;
      link.download = "applications.csv";
      link.click();
      URL.revokeObjectURL(url);
      toast.success(i18n.t("console.applications.messages.exported"));
    } catch {
      toast.error(i18n.t("console.applications.messages.exportFailed"));
    }
  }

  async function clearCache() {
    try {
      await appsApi.clearApplicationCache();
      toast.success(i18n.t("console.applications.messages.cacheCleared"));
    } catch {
      toast.error(i18n.t("console.applications.messages.cacheClearFailed"));
    }
  }

  async function deleteApplications() {
    try {
      if (confirm?.kind === "delete") {
        await appsApi.deleteApplication({ id: confirm.application.id });
        setSelected((previous) => {
          const next = new Set(previous);
          next.delete(confirm.application.id);
          return next;
        });
      } else {
        await appsApi.batchDeleteApplications({
          applicationIdsRequest: { ids: [...selected] }
        });
        setSelected(new Set());
      }
      toast.success(i18n.t("console.applications.messages.deleted"));
      reload();
    } catch {
      toast.error(i18n.t("console.applications.messages.deleteFailed"));
    }
  }

  const confirmContent = confirm === null
    ? null
    : confirm.kind === "delete"
      ? {
          confirmLabel: i18n.t("console.applications.confirm.confirm"),
          message: i18n.t("console.applications.confirm.deleteMessage", {
            name: confirm.application.name
          }),
          onConfirm: () => void deleteApplications(),
          title: i18n.t("console.applications.confirm.deleteTitle")
        }
      : {
          confirmLabel: i18n.t("console.applications.confirm.confirm"),
          message: i18n.t("console.applications.confirm.batchDeleteMessage", {
            count: i18n.formatNumber(selected.size)
          }),
          onConfirm: () => void deleteApplications(),
          title: i18n.t("console.applications.confirm.batchDeleteTitle")
        };

  return (
    <MgtPage title={i18n.t("console.applications.title")}>
      <div className="flex flex-col gap-4">
        <ApplicationFiltersBar draft={draft} onChange={setDraft} onSearch={applySearch} />
        <ApplicationToolbar
          selectedCount={selected.size}
          onAdd={() => setForm({ applicationId: null, mode: "create" })}
          onBatchDelete={() => setConfirm({ kind: "batchDelete" })}
          onClearCache={() => void clearCache()}
          onExport={() => void exportCsv()}
          onReset={reset}
        />
        {error ? (
          <div className="flex flex-col items-center justify-center gap-3 rounded-xl border border-dashed border-border bg-card/60 px-6 py-12 text-center">
            <p className="text-sm text-muted-foreground">
              {i18n.t("console.applications.table.loadFailed")}
            </p>
            <Button size="sm" type="button" variant="outline" onClick={reload}>
              {i18n.t("console.applications.table.retry")}
            </Button>
          </div>
        ) : (
          <div className="overflow-hidden rounded-xl border border-border bg-card">
            <ApplicationTable
              allSelected={allSelected}
              bare
              items={items}
              loading={loading}
              selected={selected}
              someSelected={someSelected}
              togglingId={togglingId}
              onDelete={(application) => setConfirm({ application, kind: "delete" })}
              onDetail={(application) => setDetailId(application.id)}
              onEdit={(application) =>
                setForm({ applicationId: application.id, mode: "edit" })}
              onToggleSelect={toggleSelect}
              onToggleSelectAll={toggleSelectAll}
              onToggleStatus={(application, active) => void toggleStatus(application, active)}
            />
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

      {form !== null ? (
        <ApplicationFormDialog
          applicationId={form.applicationId}
          mode={form.mode}
          open
          onOpenChange={(open) => {
            if (!open) {
              setForm(null);
            }
          }}
          onSaved={reload}
        />
      ) : null}

      <ApplicationDetailDialog
        applicationId={detailId}
        open={detailId !== null}
        onOpenChange={(open) => {
          if (!open) {
            setDetailId(null);
          }
        }}
      />

      {confirmContent !== null ? (
        <ConfirmDialog
          cancelLabel={i18n.t("console.applications.confirm.cancel")}
          confirmLabel={confirmContent.confirmLabel}
          message={confirmContent.message}
          open
          title={confirmContent.title}
          onConfirm={confirmContent.onConfirm}
          onOpenChange={(open) => {
            if (!open) {
              setConfirm(null);
            }
          }}
        />
      ) : null}
    </MgtPage>
  );
}