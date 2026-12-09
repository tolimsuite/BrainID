import type { UserSummary } from "@brainid/api-client";
import { Button, toast } from "@brainid/share-ui";
import { useEffect, useState } from "react";

import { ConfirmDialog } from "../../../components/confirm-dialog";
import { MgtPage } from "../../../components/mgt-page";
import { Pagination } from "../../../components/pagination";
import { useLocale } from "../../../hooks/use-locale";
import { i18n } from "../../../i18n";
import { usersApi } from "../../../lib/users";
import { OrganizationPanel } from "../components/organization-panel";
import { UserDetailDialog } from "../components/user-detail-dialog";
import { UserFiltersBar } from "../components/user-filters";
import { UserViewDialog } from "../components/user-view-dialog";
import type { UserViewMode } from "../components/user-view-dialog";
import { useOrganizationTree } from "../hooks/use-organization-tree";
import { useRecycleList } from "../hooks/use-recycle-list";
import { DEFAULT_FILTERS } from "../model";
import type { UserFilters } from "../model";
import { RecycleTable } from "./components/recycle-table";
import { RecycleToolbar } from "./components/recycle-toolbar";

type ConfirmState =
  | { kind: "restore"; user: UserSummary }
  | { kind: "batchRestore" }
  | { kind: "purge"; user: UserSummary }
  | { kind: "batchPurge" | "batchLogout" | "logoutAll" };

interface ViewState {
  mode: UserViewMode;
  userId: string;
}

export function UserRecycleBinPage() {
  useLocale();
  const [draft, setDraft] = useState<UserFilters>(DEFAULT_FILTERS);
  const [filters, setFilters] = useState<UserFilters>(DEFAULT_FILTERS);
  const [page, setPage] = useState(1);
  const [size, setSize] = useState(20);
  const [selected, setSelected] = useState<Set<string>>(new Set());
  const [detailUserId, setDetailUserId] = useState<string | null>(null);
  const [view, setView] = useState<ViewState | null>(null);
  const [confirm, setConfirm] = useState<ConfirmState | null>(null);

  const { items, loading, error, total, reload } = useRecycleList(filters, page, size);
  const { tree } = useOrganizationTree();

  useEffect(() => {
    const pages = Math.max(1, Math.ceil(total / size));
    if (page > pages) {
      setPage(pages);
    }
  }, [total, size, page]);

  const allSelected = items.length > 0 && items.every((user) => selected.has(user.id));
  const someSelected = !allSelected && items.some((user) => selected.has(user.id));

  function applySearch() {
    if (draft.id.trim() !== "" && !/^\d+$/.test(draft.id.trim())) {
      toast.error(i18n.t("console.users.messages.invalidId"));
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

  function selectOrganization(organizationId: string | null) {
    setDraft((previous) => ({ ...previous, organizationId }));
    setFilters((previous) => ({ ...previous, organizationId }));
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
    setSelected(isSelected ? new Set(items.map((user) => user.id)) : new Set());
  }

  async function exportCsv() {
    try {
      const response = await usersApi.exportRecycleBinUsers({
        departmentScope: filters.organizationId === null ? undefined : filters.departmentScope,
        email: filters.email.trim() === "" ? undefined : filters.email.trim(),
        id: filters.id.trim() === "" ? undefined : filters.id.trim(),
        name: filters.name.trim() === "" ? undefined : filters.name.trim(),
        organizationId: filters.organizationId ?? undefined,
        phone: filters.phone.trim() === "" ? undefined : filters.phone.trim(),
        sort: filters.sort,
        source: filters.source,
        status: filters.status
      });
      const blob = new Blob([response.data], { type: "text/csv;charset=utf-8" });
      const url = URL.createObjectURL(blob);
      const link = document.createElement("a");
      link.href = url;
      link.download = "recycle-bin.csv";
      link.click();
      URL.revokeObjectURL(url);
      toast.success(i18n.t("console.users.messages.exported"));
    } catch {
      toast.error(i18n.t("console.users.messages.exportFailed"));
    }
  }

  async function restoreUsers() {
    try {
      if (confirm?.kind === "restore") {
        await usersApi.restoreUser({ id: confirm.user.id });
        setSelected((previous) => {
          const next = new Set(previous);
          next.delete(confirm.user.id);
          return next;
        });
      } else {
        await usersApi.batchRestoreUsers({ userIdsRequest: { ids: [...selected] } });
        setSelected(new Set());
      }
      toast.success(i18n.t("console.users.recycle.messages.restored"));
      reload();
    } catch {
      toast.error(i18n.t("console.users.recycle.messages.restoreFailed"));
    }
  }

  async function purgeUsers() {
    try {
      if (confirm?.kind === "purge") {
        await usersApi.purgeUser({ id: confirm.user.id });
        setSelected((previous) => {
          const next = new Set(previous);
          next.delete(confirm.user.id);
          return next;
        });
      } else {
        await usersApi.batchPurgeUsers({ userIdsRequest: { ids: [...selected] } });
        setSelected(new Set());
      }
      toast.success(i18n.t("console.users.recycle.messages.purged"));
      reload();
    } catch {
      toast.error(i18n.t("console.users.recycle.messages.purgeFailed"));
    }
  }

  async function logoutSelected() {
    try {
      const response = await usersApi.logoutUserSessions({
        userIdsRequest: { ids: [...selected] }
      });
      toast.success(i18n.t("console.users.messages.logoutDone", {
        count: i18n.formatNumber(Number(response.data.accounts))
      }));
    } catch {
      toast.error(i18n.t("console.users.messages.logoutFailed"));
    }
  }

  async function logoutAllUsers() {
    try {
      const response = await usersApi.logoutAllUserSessions();
      toast.success(i18n.t("console.users.messages.logoutDone", {
        count: i18n.formatNumber(Number(response.data.accounts))
      }));
    } catch {
      toast.error(i18n.t("console.users.messages.logoutFailed"));
    }
  }

  const confirmContent = confirm === null
    ? null
    : confirm.kind === "restore"
      ? {
          confirmLabel: i18n.t("console.users.recycle.confirm.confirm"),
          message: i18n.t("console.users.recycle.confirm.restoreMessage", {
            name: confirm.user.displayName ?? confirm.user.loginName
          }),
          onConfirm: () => void restoreUsers(),
          title: i18n.t("console.users.recycle.confirm.restoreTitle")
        }
      : confirm.kind === "batchRestore"
        ? {
            confirmLabel: i18n.t("console.users.recycle.confirm.confirm"),
            message: i18n.t("console.users.recycle.confirm.batchRestoreMessage", {
              count: i18n.formatNumber(selected.size)
            }),
            onConfirm: () => void restoreUsers(),
            title: i18n.t("console.users.recycle.confirm.batchRestoreTitle")
          }
        : confirm.kind === "purge"
          ? {
              confirmLabel: i18n.t("console.users.recycle.confirm.confirm"),
              message: i18n.t("console.users.recycle.confirm.purgeMessage", {
                name: confirm.user.displayName ?? confirm.user.loginName
              }),
              onConfirm: () => void purgeUsers(),
              title: i18n.t("console.users.recycle.confirm.purgeTitle")
            }
          : confirm.kind === "batchPurge"
            ? {
                confirmLabel: i18n.t("console.users.recycle.confirm.confirm"),
                message: i18n.t("console.users.recycle.confirm.batchPurgeMessage", {
                  count: i18n.formatNumber(selected.size)
                }),
                onConfirm: () => void purgeUsers(),
                title: i18n.t("console.users.recycle.confirm.batchPurgeTitle")
              }
            : confirm.kind === "batchLogout"
              ? {
                  confirmLabel: i18n.t("console.users.confirm.logoutConfirm"),
                  message: i18n.t("console.users.confirm.logoutMessage"),
                  onConfirm: () => void logoutSelected(),
                  title: i18n.t("console.users.confirm.logoutTitle")
                }
              : {
                  confirmLabel: i18n.t("console.users.confirm.logoutConfirm"),
                  message: i18n.t("console.users.confirm.logoutAllMessage"),
                  onConfirm: () => void logoutAllUsers(),
                  title: i18n.t("console.users.confirm.logoutAllTitle")
                };

  return (
    <MgtPage title={i18n.t("console.users.recycle.title")}>
      <div className="flex flex-col gap-4 lg:flex-row lg:items-start">
        <OrganizationPanel
          organizations={tree}
          selected={filters.organizationId}
          onSelect={selectOrganization}
        />
        <div className="flex min-w-0 flex-1 flex-col gap-4">
          <UserFiltersBar draft={draft} onChange={setDraft} onSearch={applySearch} />
          <RecycleToolbar
            selectedCount={selected.size}
            onBatchLogout={() => setConfirm({ kind: "batchLogout" })}
            onBatchPurge={() => setConfirm({ kind: "batchPurge" })}
            onBatchRestore={() => setConfirm({ kind: "batchRestore" })}
            onExport={() => void exportCsv()}
            onLogoutAll={() => setConfirm({ kind: "logoutAll" })}
            onReset={reset}
          />
          {error ? (
            <div className="flex flex-col items-center justify-center gap-3 rounded-xl border border-dashed border-border bg-card/60 px-6 py-12 text-center">
              <p className="text-sm text-muted-foreground">
                {i18n.t("console.users.table.loadFailed")}
              </p>
              <Button size="sm" type="button" variant="outline" onClick={reload}>
                {i18n.t("console.users.table.retry")}
              </Button>
            </div>
          ) : (
            <div className="overflow-hidden rounded-xl border border-border bg-card">
              <RecycleTable
                allSelected={allSelected}
                bare
                items={items}
                loading={loading}
                selected={selected}
                someSelected={someSelected}
                onBindings={(user) => setView({ mode: "bindings", userId: user.id })}
                onDetail={(user) => setDetailUserId(user.id)}
                onLoginRecords={(user) => setView({ mode: "logins", userId: user.id })}
                onPurge={(user) => setConfirm({ kind: "purge", user })}
                onRestore={(user) => setConfirm({ kind: "restore", user })}
                onToggleSelect={toggleSelect}
                onToggleSelectAll={toggleSelectAll}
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
      </div>

      <UserDetailDialog
        open={detailUserId !== null}
        userId={detailUserId}
        onOpenChange={(open) => {
          if (!open) {
            setDetailUserId(null);
          }
        }}
      />

      {view !== null ? (
        <UserViewDialog
          mode={view.mode}
          open
          userId={view.userId}
          onOpenChange={(open) => {
            if (!open) {
              setView(null);
            }
          }}
        />
      ) : null}

      {confirmContent !== null ? (
        <ConfirmDialog
          cancelLabel={i18n.t("console.users.recycle.confirm.cancel")}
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