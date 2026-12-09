import type { UserGroupNode } from "@brainid/api-client";
import { Button, toast } from "@brainid/share-ui";
import { useState } from "react";

import { ConfirmDialog } from "../../components/confirm-dialog";
import { MgtPage } from "../../components/mgt-page";
import { useLocale } from "../../hooks/use-locale";
import { i18n } from "../../i18n";
import { groupsApi } from "../../lib/user-groups";
import { UserGroupDetailDialog } from "./components/user-group-detail-dialog";
import { UserGroupFiltersBar } from "./components/user-group-filters";
import { UserGroupFormDialog } from "./components/user-group-form-dialog";
import type { UserGroupFormMode } from "./components/user-group-form-dialog";
import { UserGroupTable } from "./components/user-group-table";
import { UserGroupToolbar } from "./components/user-group-toolbar";
import { useUserGroups } from "./hooks/use-user-groups";
import { DEFAULT_FILTERS } from "./model";
import type { UserGroupFilters } from "./model";

type ConfirmState =
  | { group: UserGroupNode; kind: "delete" }
  | { kind: "batchDelete" | "batchLogout" };

interface FormState {
  group: UserGroupNode | null;
  mode: UserGroupFormMode;
}

export function UserGroupsPage() {
  useLocale();
  const [draft, setDraft] = useState<UserGroupFilters>(DEFAULT_FILTERS);
  const [filters, setFilters] = useState<UserGroupFilters>(DEFAULT_FILTERS);
  const { items, loading, error, total, reload } = useUserGroups(filters);
  const [selected, setSelected] = useState<Set<string>>(new Set());
  const [form, setForm] = useState<FormState | null>(null);
  const [detailId, setDetailId] = useState<string | null>(null);
  const [confirm, setConfirm] = useState<ConfirmState | null>(null);

  const allSelected = items.length > 0 && items.every((group) => selected.has(group.id));
  const someSelected = !allSelected && items.some((group) => selected.has(group.id));

  function applySearch() {
    setFilters(draft);
    setSelected(new Set());
  }

  function reset() {
    setDraft(DEFAULT_FILTERS);
    setFilters(DEFAULT_FILTERS);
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
    setSelected(isSelected ? new Set(items.map((group) => group.id)) : new Set());
  }

  async function exportCsv() {
    try {
      const response = await groupsApi.exportUserGroups({
        code: filters.code.trim() === "" ? undefined : filters.code.trim(),
        name: filters.name.trim() === "" ? undefined : filters.name.trim(),
        status: filters.status
      });
      const blob = new Blob([response.data], { type: "text/csv;charset=utf-8" });
      const url = URL.createObjectURL(blob);
      const link = document.createElement("a");
      link.href = url;
      link.download = "user-groups.csv";
      link.click();
      URL.revokeObjectURL(url);
      toast.success(i18n.t("console.userGroups.messages.exported"));
    } catch {
      toast.error(i18n.t("console.userGroups.messages.exportFailed"));
    }
  }

  async function deleteGroups() {
    try {
      if (confirm?.kind === "delete") {
        await groupsApi.deleteUserGroup({ id: confirm.group.id });
        setSelected((previous) => {
          const next = new Set(previous);
          next.delete(confirm.group.id);
          return next;
        });
      } else {
        await groupsApi.batchDeleteUserGroups({ userGroupIdsRequest: { ids: [...selected] } });
        setSelected(new Set());
      }
      toast.success(i18n.t("console.userGroups.messages.deleted"));
      reload();
    } catch {
      toast.error(i18n.t("console.userGroups.messages.deleteFailed"));
    }
  }

  async function logoutSelected() {
    try {
      const response = await groupsApi.logoutUserGroupSessions({
        userGroupIdsRequest: { ids: [...selected] }
      });
      toast.success(i18n.t("console.userGroups.messages.logoutDone", {
        count: i18n.formatNumber(Number(response.data.accounts))
      }));
    } catch {
      toast.error(i18n.t("console.userGroups.messages.logoutFailed"));
    }
  }

  async function reorder(orderedIds: string[]) {
    try {
      await groupsApi.reorderUserGroups({ userGroupReorderRequest: { orderedIds } });
      reload();
    } catch {
      toast.error(i18n.t("console.userGroups.messages.reorderFailed"));
      reload();
    }
  }

  const confirmContent = confirm === null
    ? null
    : confirm.kind === "delete"
      ? {
          confirmLabel: i18n.t("console.userGroups.confirm.confirm"),
          message: i18n.t("console.userGroups.confirm.deleteMessage", {
            name: confirm.group.name
          }),
          onConfirm: () => void deleteGroups(),
          title: i18n.t("console.userGroups.confirm.deleteTitle")
        }
      : confirm.kind === "batchDelete"
        ? {
            confirmLabel: i18n.t("console.userGroups.confirm.confirm"),
            message: i18n.t("console.userGroups.confirm.batchDeleteMessage", {
              count: i18n.formatNumber(selected.size)
            }),
            onConfirm: () => void deleteGroups(),
            title: i18n.t("console.userGroups.confirm.batchDeleteTitle")
          }
        : {
            confirmLabel: i18n.t("console.userGroups.confirm.logoutConfirm"),
            message: i18n.t("console.userGroups.confirm.logoutMessage"),
            onConfirm: () => void logoutSelected(),
            title: i18n.t("console.userGroups.confirm.logoutTitle")
          };

  return (
    <MgtPage
      title={i18n.t("console.userGroups.title", {
        count: i18n.formatNumber(total)
      })}
    >
      <div className="flex flex-col gap-4">
        <UserGroupFiltersBar draft={draft} onChange={setDraft} onSearch={applySearch} />
        <UserGroupToolbar
          selectedCount={selected.size}
          onAdd={() => setForm({ group: null, mode: "create" })}
          onBatchDelete={() => setConfirm({ kind: "batchDelete" })}
          onBatchLogout={() => setConfirm({ kind: "batchLogout" })}
          onExport={() => void exportCsv()}
          onReset={reset}
        />
        {error ? (
          <div className="flex flex-col items-center justify-center gap-3 rounded-xl border border-dashed border-border bg-card/60 px-6 py-12 text-center">
            <p className="text-sm text-muted-foreground">
              {i18n.t("console.userGroups.table.loadFailed")}
            </p>
            <Button size="sm" type="button" variant="outline" onClick={reload}>
              {i18n.t("console.userGroups.table.retry")}
            </Button>
          </div>
        ) : (
          <UserGroupTable
            allSelected={allSelected}
            items={items}
            loading={loading}
            selected={selected}
            someSelected={someSelected}
            onDelete={(group) => setConfirm({ group, kind: "delete" })}
            onDetail={(group) => setDetailId(group.id)}
            onEdit={(group) => setForm({ group, mode: "edit" })}
            onReorder={(orderedIds) => void reorder(orderedIds)}
            onToggleSelect={toggleSelect}
            onToggleSelectAll={toggleSelectAll}
          />
        )}
      </div>

      {form !== null ? (
        <UserGroupFormDialog
          group={form.group}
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

      <UserGroupDetailDialog
        groupId={detailId}
        open={detailId !== null}
        onOpenChange={(open) => {
          if (!open) {
            setDetailId(null);
          }
        }}
      />

      {confirmContent !== null ? (
        <ConfirmDialog
          cancelLabel={i18n.t("console.userGroups.confirm.cancel")}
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