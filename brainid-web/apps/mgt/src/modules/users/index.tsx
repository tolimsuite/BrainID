import type { UserSummary } from "@brainid/api-client";
import { Button, toast } from "@brainid/share-ui";
import { useEffect, useState } from "react";

import { MgtPage } from "../../components/mgt-page";
import { Pagination } from "../../components/pagination";
import { useLocale } from "../../hooks/use-locale";
import { i18n } from "../../i18n";
import { usersApi } from "../../lib/users";
import { ConfirmDialog } from "../../components/confirm-dialog";
import { OrganizationPanel } from "./components/organization-panel";
import { UserDetailDialog } from "./components/user-detail-dialog";
import { UserFiltersBar } from "./components/user-filters";
import { UserFormDialog } from "./components/user-form-dialog";
import type { UserFormMode } from "./components/user-form-dialog";
import { UserTable } from "./components/user-table";
import { UserToolbar } from "./components/user-toolbar";
import { UserViewDialog } from "./components/user-view-dialog";
import type { UserViewMode } from "./components/user-view-dialog";
import { useOrganizationTree } from "./hooks/use-organization-tree";
import { useUserList } from "./hooks/use-user-list";
import { DEFAULT_FILTERS } from "./model";
import type { UserFilters } from "./model";

type ConfirmState =
  | { kind: "delete"; user: UserSummary }
  | { kind: "batchDelete" | "batchLogout" | "logoutAll" };

interface FormState {
  mode: UserFormMode;
  user: UserSummary | null;
}

interface ViewState {
  mode: UserViewMode;
  userId: string;
}

export function UsersPage() {
  useLocale();
  const [draft, setDraft] = useState<UserFilters>(DEFAULT_FILTERS);
  const [filters, setFilters] = useState<UserFilters>(DEFAULT_FILTERS);
  const [page, setPage] = useState(1);
  const [size, setSize] = useState(20);
  const [selected, setSelected] = useState<Set<string>>(new Set());
  const [form, setForm] = useState<FormState | null>(null);
  const [detailUserId, setDetailUserId] = useState<string | null>(null);
  const [view, setView] = useState<ViewState | null>(null);
  const [confirm, setConfirm] = useState<ConfirmState | null>(null);

  const { items, loading, error, total, reload } = useUserList(filters, page, size);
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
      const response = await usersApi.exportUsers({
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
      link.download = "users.csv";
      link.click();
      URL.revokeObjectURL(url);
      toast.success(i18n.t("console.users.messages.exported"));
    } catch {
      toast.error(i18n.t("console.users.messages.exportFailed"));
    }
  }

  async function deleteUsers() {
    try {
      if (confirm?.kind === "delete") {
        await usersApi.deleteUser({ id: confirm.user.id });
        setSelected((previous) => {
          const next = new Set(previous);
          next.delete(confirm.user.id);
          return next;
        });
      } else {
        await usersApi.batchDeleteUsers({ userIdsRequest: { ids: [...selected] } });
        setSelected(new Set());
      }
      toast.success(i18n.t("console.users.messages.deleted"));
      reload();
    } catch {
      toast.error(i18n.t("console.users.messages.deleteFailed"));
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
    : confirm.kind === "delete"
      ? {
          confirmLabel: i18n.t("console.users.confirm.confirm"),
          message: i18n.t("console.users.confirm.deleteMessage", {
            name: confirm.user.displayName ?? confirm.user.loginName
          }),
          onConfirm: () => void deleteUsers(),
          title: i18n.t("console.users.confirm.deleteTitle")
        }
      : confirm.kind === "batchDelete"
        ? {
            confirmLabel: i18n.t("console.users.confirm.confirm"),
            message: i18n.t("console.users.confirm.batchDeleteMessage", {
              count: i18n.formatNumber(selected.size)
            }),
            onConfirm: () => void deleteUsers(),
            title: i18n.t("console.users.confirm.batchDeleteTitle")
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
    <MgtPage title={i18n.t("console.users.title")}>
      <div className="flex flex-col gap-4 lg:flex-row lg:items-start">
        <OrganizationPanel
          organizations={tree}
          selected={filters.organizationId}
          onSelect={selectOrganization}
        />
        <div className="flex min-w-0 flex-1 flex-col gap-4">
          <UserFiltersBar draft={draft} onChange={setDraft} onSearch={applySearch} />
          <UserToolbar
            selectedCount={selected.size}
            onAdd={() => setForm({ mode: "create", user: null })}
            onBatchDelete={() => setConfirm({ kind: "batchDelete" })}
            onBatchLogout={() => setConfirm({ kind: "batchLogout" })}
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
              <UserTable
                allSelected={allSelected}
                bare
                items={items}
                loading={loading}
                selected={selected}
                someSelected={someSelected}
                onBindings={(user) => setView({ mode: "bindings", userId: user.id })}
                onDelete={(user) => setConfirm({ kind: "delete", user })}
                onDetail={(user) => setDetailUserId(user.id)}
                onEdit={(user) => setForm({ mode: "edit", user })}
                onLoginRecords={(user) => setView({ mode: "logins", userId: user.id })}
                onPassword={(user) => setForm({ mode: "password", user })}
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

      {form !== null ? (
        <UserFormDialog
          mode={form.mode}
          open
          user={form.user}
          onOpenChange={(open) => {
            if (!open) {
              setForm(null);
            }
          }}
          onSaved={reload}
        />
      ) : null}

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
          cancelLabel={i18n.t("console.users.confirm.cancel")}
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