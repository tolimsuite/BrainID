import type { OrganizationNode } from "@brainid/api-client";
import { Button, toast } from "@brainid/share-ui";
import { useState } from "react";

import { MgtPage } from "../../components/mgt-page";
import { useLocale } from "../../hooks/use-locale";
import { i18n } from "../../i18n";
import { organizationsApi } from "../../lib/organizations";
import { ConfirmDialog } from "../../components/confirm-dialog";
import { OrganizationFiltersBar } from "./components/organization-filters";
import { OrganizationFormDialog } from "./components/organization-form-dialog";
import type { OrganizationDialogMode } from "./components/organization-form-dialog";
import { OrganizationTable } from "./components/organization-table";
import { OrganizationToolbar } from "./components/organization-toolbar";
import { useOrganizations } from "./hooks/use-organizations";
import { DEFAULT_FILTERS, findOrganization, flattenTree } from "./model";
import type { OrganizationFilters } from "./model";

interface DialogState {
  organization: OrganizationNode | null;
  mode: OrganizationDialogMode;
  parent: OrganizationNode | null;
}

type ConfirmState =
  | { organization: OrganizationNode; kind: "delete" }
  | { kind: "batchDelete" | "logout" };

export function OrganizationPage() {
  useLocale();
  const [draft, setDraft] = useState<OrganizationFilters>(DEFAULT_FILTERS);
  const [filters, setFilters] = useState<OrganizationFilters>(DEFAULT_FILTERS);
  const { tree, error, loading, reload } = useOrganizations(filters);
  const [selected, setSelected] = useState<Set<string>>(new Set());
  const [collapsed, setCollapsed] = useState<Set<string>>(new Set());
  const [dialog, setDialog] = useState<DialogState | null>(null);
  const [confirm, setConfirm] = useState<ConfirmState | null>(null);

  const flattened = flattenTree(tree);
  const allSelected = flattened.length > 0 && flattened.every((node) => selected.has(node.id));
  const someSelected = !allSelected && flattened.some((node) => selected.has(node.id));

  function parentOf(node: OrganizationNode): OrganizationNode | null {
    return node.parentId === null || node.parentId === undefined
      ? null
      : findOrganization(tree, node.parentId) ?? null;
  }

  function applySearch() {
    setFilters(draft);
    setSelected(new Set());
  }

  function reset() {
    setDraft(DEFAULT_FILTERS);
    setFilters(DEFAULT_FILTERS);
    setSelected(new Set());
    setCollapsed(new Set());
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
    setSelected(isSelected ? new Set(flattened.map((node) => node.id)) : new Set());
  }

  function toggleCollapse(id: string) {
    setCollapsed((previous) => {
      const next = new Set(previous);
      if (next.has(id)) {
        next.delete(id);
      } else {
        next.add(id);
      }
      return next;
    });
  }

  function toggleExpandAll() {
    setCollapsed((previous) =>
      previous.size === 0
        ? new Set(flattened.filter((node) => node.children.length > 0).map((node) => node.id))
        : new Set()
    );
  }

  async function exportCsv() {
    try {
      const response = await organizationsApi.exportOrganizations({
        code: filters.code.trim() === "" ? undefined : filters.code.trim(),
        name: filters.name.trim() === "" ? undefined : filters.name.trim(),
        status: filters.status
      });
      const blob = new Blob([response.data], { type: "text/csv;charset=utf-8" });
      const url = URL.createObjectURL(blob);
      const link = document.createElement("a");
      link.href = url;
      link.download = "organizations.csv";
      link.click();
      URL.revokeObjectURL(url);
      toast.success(i18n.t("console.organization.messages.exported"));
    } catch {
      toast.error(i18n.t("console.organization.messages.exportFailed"));
    }
  }

  async function deleteOrganization(node: OrganizationNode) {
    try {
      await organizationsApi.deleteOrganization({ id: node.id });
      toast.success(i18n.t("console.organization.messages.deleted"));
      setSelected((previous) => {
        const next = new Set(previous);
        next.delete(node.id);
        return next;
      });
      reload();
    } catch {
      toast.error(i18n.t("console.organization.messages.deleteFailed"));
    }
  }

  async function batchDelete() {
    try {
      await organizationsApi.batchDeleteOrganizations({
        organizationIdsRequest: { ids: [...selected] }
      });
      toast.success(i18n.t("console.organization.messages.deleted"));
      setSelected(new Set());
      reload();
    } catch {
      toast.error(i18n.t("console.organization.messages.deleteFailed"));
    }
  }

  async function logoutSessions() {
    try {
      const response = await organizationsApi.logoutOrganizationSessions({
        organizationIdsRequest: { ids: [...selected] }
      });
      toast.success(i18n.t("console.organization.messages.logoutDone", {
        count: i18n.formatNumber(Number(response.data.accounts))
      }));
    } catch {
      toast.error(i18n.t("console.organization.messages.logoutFailed"));
    }
  }

  async function reorder(parentId: string | null, orderedIds: string[]) {
    try {
      await organizationsApi.reorderOrganizations({
        organizationReorderRequest: { orderedIds, parentId }
      });
      reload();
    } catch {
      toast.error(i18n.t("console.organization.messages.reorderFailed"));
      reload();
    }
  }

  const confirmContent = confirm === null
    ? null
    : confirm.kind === "delete"
      ? {
          confirmLabel: i18n.t("console.organization.confirm.confirm"),
          message: i18n.t("console.organization.confirm.deleteMessage", {
            name: confirm.organization.name
          }),
          onConfirm: () => void deleteOrganization(confirm.organization),
          title: i18n.t("console.organization.confirm.deleteTitle")
        }
      : confirm.kind === "batchDelete"
        ? {
            confirmLabel: i18n.t("console.organization.confirm.confirm"),
            message: i18n.t("console.organization.confirm.batchDeleteMessage", {
              count: i18n.formatNumber(selected.size)
            }),
            onConfirm: () => void batchDelete(),
            title: i18n.t("console.organization.confirm.batchDeleteTitle")
          }
        : {
            confirmLabel: i18n.t("console.organization.confirm.logoutConfirm"),
            message: i18n.t("console.organization.confirm.logoutMessage"),
            onConfirm: () => void logoutSessions(),
            title: i18n.t("console.organization.confirm.logoutTitle")
          };

  return (
    <MgtPage title={i18n.t("console.organization.title")}>
      <div className="flex flex-col gap-4">
        <OrganizationFiltersBar draft={draft} onChange={setDraft} onSearch={applySearch} />
        <OrganizationToolbar
          selectedCount={selected.size}
          onAdd={() => setDialog({ organization: null, mode: "create", parent: null })}
          onBatchDelete={() => setConfirm({ kind: "batchDelete" })}
          onBatchLogout={() => setConfirm({ kind: "logout" })}
          onExport={() => void exportCsv()}
          onReset={reset}
          onToggleExpand={toggleExpandAll}
        />
        {error ? (
          <div className="flex flex-col items-center justify-center gap-3 rounded-xl border border-dashed border-border bg-card/60 px-6 py-12 text-center">
            <p className="text-sm text-muted-foreground">
              {i18n.t("console.organization.table.loadFailed")}
            </p>
            <Button size="sm" type="button" variant="outline" onClick={reload}>
              {i18n.t("console.organization.table.retry")}
            </Button>
          </div>
        ) : (
          <OrganizationTable
            allSelected={allSelected}
            collapsed={collapsed}
            loading={loading}
            selected={selected}
            someSelected={someSelected}
            tree={tree}
            onAddChild={(node) =>
              setDialog({ organization: null, mode: "create", parent: node })}
            onDelete={(node) => setConfirm({ organization: node, kind: "delete" })}
            onDetail={(node) =>
              setDialog({ organization: node, mode: "detail", parent: parentOf(node) })}
            onEdit={(node) =>
              setDialog({ organization: node, mode: "edit", parent: parentOf(node) })}
            onReorder={(parentId, orderedIds) => void reorder(parentId, orderedIds)}
            onToggleCollapse={toggleCollapse}
            onToggleSelect={toggleSelect}
            onToggleSelectAll={toggleSelectAll}
          />
        )}
      </div>

      {dialog !== null ? (
        <OrganizationFormDialog
          organization={dialog.organization}
          mode={dialog.mode}
          open
          parent={dialog.parent}
          onOpenChange={(open) => {
            if (!open) {
              setDialog(null);
            }
          }}
          onSaved={reload}
        />
      ) : null}

      {confirmContent !== null ? (
        <ConfirmDialog
          cancelLabel={i18n.t("console.organization.confirm.cancel")}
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