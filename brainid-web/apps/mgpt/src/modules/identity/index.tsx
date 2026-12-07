import { useEffect, useMemo, useState, type FormEvent } from 'react';

import type { UserView } from '@brainid/api-client';
import { Card, toast } from '@brainid/share-ui';

import { useDiscardGuard } from '../../hooks/use-discard-guard';
import { useGsapReveal } from '../../hooks/use-gsap-reveal';
import { i18n, useI18n } from '../../i18n';
import {
  createUser,
  deleteUsers,
  exportUsers,
  updateUser,
  updateUserStatus
} from '../../services/users';
import { fetchUserTags, type UserTagView } from '../../services/user-tags';
import { downloadBlob } from '../../utils/download';
import { describeError } from '../../utils/errors';
import { BulkDeleteUsersDialog, DeleteUserDialog } from './components/user-delete-dialogs';
import { UserFormDialog } from './components/user-form-dialog';
import { UserImpersonationDialogs } from './components/user-impersonation-dialogs';
import { UserImportDialog } from './components/user-import-dialog';
import { UserTagsDialog } from './components/user-tags-dialog';
import { UsersTable } from './components/users-table';
import { UsersFilterBar, UsersHeader } from './components/users-toolbar';
import { STATUS_ALL, TAG_ALL, useUsersQuery } from './hooks/use-users-query';
import {
  buildUserPayload,
  emptyForm,
  STATUS_ACTIVE,
  STATUS_DISABLED,
  toForm,
  type FormState
} from './user-form';

export function IdentityPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const {
    rows,
    total,
    totalPage,
    page,
    pageSize,
    setPage,
    searchInput,
    setSearchInput,
    search,
    statusFilter,
    tagFilter,
    loading,
    failed,
    reload,
    submitSearch,
    changeStatusFilter,
    changeTagFilter,
    changePageSize
  } = useUsersQuery();

  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<UserView | null>(null);
  const [form, setForm] = useState<FormState>(() => emptyForm());
  const [saving, setSaving] = useState(false);
  const [formError, setFormError] = useState('');
  const { markClean, handleOpenChange } = useDiscardGuard(form, dialogOpen, setDialogOpen, t);
  const [deleteTarget, setDeleteTarget] = useState<UserView | null>(null);
  const [deleting, setDeleting] = useState(false);
  const [selectedIds, setSelectedIds] = useState<Set<string>>(() => new Set());
  const [bulkAction, setBulkAction] = useState(false);
  const [bulkDeleteOpen, setBulkDeleteOpen] = useState(false);
  const [importOpen, setImportOpen] = useState(false);

  const [tags, setTags] = useState<UserTagView[]>([]);
  const [exporting, setExporting] = useState(false);
  const [tagDialogUser, setTagDialogUser] = useState<UserView | null>(null);
  const [impersonateTarget, setImpersonateTarget] = useState<UserView | null>(null);

  useEffect(() => {
    setSelectedIds(new Set());
  }, [page, pageSize, search, statusFilter, tagFilter]);

  useEffect(() => {
    let active = true;
    fetchUserTags(1, 100)
      .then((result) => {
        if (active) {
          setTags(result.rows ?? []);
        }
      })
      .catch((error) => {
        if (active) {
          toast.error(describeError(error, i18n.t('users.tagsDialog.loadFailed')), {
            id: 'user-tag-options'
          });
        }
      });
    return () => {
      active = false;
    };
  }, []);

  const statusItems = useMemo(
    () => [
      { value: STATUS_ALL, label: t('users.status.all') },
      { value: String(STATUS_ACTIVE), label: t('users.status.active') },
      { value: String(STATUS_DISABLED), label: t('users.status.disabled') }
    ],
    [t]
  );

  const formStatusItems = useMemo(
    () => [
      { value: String(STATUS_ACTIVE), label: t('users.status.active') },
      { value: String(STATUS_DISABLED), label: t('users.status.disabled') }
    ],
    [t]
  );

  const tagFilterItems = useMemo(
    () => [
      { value: TAG_ALL, label: t('users.allTags') },
      ...tags.map((tag) => ({ value: tag.id, label: tag.name }))
    ],
    [t, tags]
  );

  function setField<K extends keyof FormState>(key: K, value: FormState[K]) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  function openCreate() {
    const next = emptyForm();
    setEditing(null);
    setForm(next);
    markClean(next);
    setFormError('');
    setDialogOpen(true);
  }

  function openEdit(user: UserView) {
    setEditing(user);
    const next = toForm(user);
    setForm(next);
    markClean(next);
    setFormError('');
    setDialogOpen(true);
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving) {
      return;
    }
    const username = form.username.trim();
    const displayName = form.displayName.trim();
    setFormError('');
    if (!username) {
      const message = t('users.form.usernameRequired');
      setFormError(message);
      toast.error(message, { id: 'user-form' });
      return;
    }
    if (!displayName) {
      const message = t('users.form.displayNameRequired');
      setFormError(message);
      toast.error(message, { id: 'user-form' });
      return;
    }

    const payload = buildUserPayload(form);

    setSaving(true);
    try {
      if (editing) {
        await updateUser(payload);
        toast.success(t('users.updated'), { id: 'user-save' });
      } else {
        await createUser(payload);
        toast.success(t('users.created'), { id: 'user-save' });
      }
      setDialogOpen(false);
      reload();
    } catch (error) {
      const message = describeError(error, t('users.saveFailed'));
      setFormError(message);
      toast.error(message, { id: 'user-save', duration: 8000 });
    } finally {
      setSaving(false);
    }
  }

  async function confirmDelete() {
    if (!deleteTarget || deleting) {
      return;
    }
    setDeleting(true);
    try {
      await deleteUsers(deleteTarget.id ? [deleteTarget.id] : []);
      toast.success(t('users.deleted'), { id: 'user-delete' });
      setDeleteTarget(null);
      if (rows.length === 1 && page > 1) {
        setPage((current) => current - 1);
      } else {
        reload();
      }
    } catch (error) {
      toast.error(describeError(error, t('users.deleteFailed')), { id: 'user-delete' });
    } finally {
      setDeleting(false);
    }
  }

  function toggleSelection(id: string | undefined, checked: boolean) {
    if (!id) {
      return;
    }
    setSelectedIds((current) => {
      const next = new Set(current);
      if (checked) {
        next.add(id);
      } else {
        next.delete(id);
      }
      return next;
    });
  }

  function toggleAll(checked: boolean) {
    setSelectedIds(
      checked ? new Set(rows.flatMap((user) => (user.id ? [user.id] : []))) : new Set()
    );
  }

  async function handleBulkStatus(status: number) {
    if (selectedIds.size === 0 || bulkAction) {
      return;
    }
    setBulkAction(true);
    try {
      await Promise.all([...selectedIds].map((id) => updateUserStatus({ id, status })));
      toast.success(status === STATUS_ACTIVE ? t('users.bulkEnabled') : t('users.bulkDisabled'), {
        id: 'users-bulk'
      });
      setSelectedIds(new Set());
      reload();
    } catch (error) {
      toast.error(describeError(error, t('users.bulkFailed')), { id: 'users-bulk' });
    } finally {
      setBulkAction(false);
    }
  }

  async function confirmBulkDelete() {
    if (selectedIds.size === 0 || bulkAction) {
      return;
    }
    setBulkAction(true);
    try {
      await deleteUsers([...selectedIds]);
      toast.success(t('users.bulkDeleted'), { id: 'users-bulk' });
      setBulkDeleteOpen(false);
      setSelectedIds(new Set());
      reload();
    } catch (error) {
      toast.error(describeError(error, t('users.deleteFailed')), { id: 'users-bulk' });
    } finally {
      setBulkAction(false);
    }
  }

  async function handleExport() {
    if (exporting) {
      return;
    }
    setExporting(true);
    try {
      const result = await exportUsers({
        username: search || undefined,
        status: statusFilter === STATUS_ALL ? undefined : Number(statusFilter),
        tagId: tagFilter === TAG_ALL ? undefined : tagFilter
      });
      downloadBlob(result.blob, result.fileName || 'users.csv');
      toast.success(t('users.export.success'), { id: 'users-export' });
    } catch (error) {
      toast.error(describeError(error, t('users.export.failed')), { id: 'users-export' });
    } finally {
      setExporting(false);
    }
  }

  function openImpersonation(user: UserView) {
    setImpersonateTarget(user);
  }

  const allSelected =
    rows.length > 0 && rows.every((user) => Boolean(user.id && selectedIds.has(user.id)));
  const someSelected = selectedIds.size > 0 && !allSelected;

  return (
    <div ref={scope} className="space-y-6">
      <UsersHeader
        exporting={exporting}
        onRefresh={reload}
        onExport={() => void handleExport()}
        onOpenImport={() => setImportOpen(true)}
        onCreate={openCreate}
      />

      <Card className="gap-0 overflow-hidden p-0">
        <UsersFilterBar
          searchInput={searchInput}
          statusFilter={statusFilter}
          tagFilter={tagFilter}
          statusItems={statusItems}
          tagFilterItems={tagFilterItems}
          onSearchInputChange={setSearchInput}
          onSearch={submitSearch}
          onStatusFilterChange={changeStatusFilter}
          onTagFilterChange={changeTagFilter}
        />

        <UsersTable
          rows={rows}
          loading={loading}
          failed={failed}
          selectedIds={selectedIds}
          selectedCount={selectedIds.size}
          allSelected={allSelected}
          someSelected={someSelected}
          bulkAction={bulkAction}
          page={page}
          pageSize={pageSize}
          total={total}
          totalPage={totalPage}
          onToggleSelection={toggleSelection}
          onToggleAll={toggleAll}
          onBulkStatus={handleBulkStatus}
          onOpenBulkDelete={() => setBulkDeleteOpen(true)}
          onClearSelection={() => setSelectedIds(new Set())}
          onRetry={reload}
          onPrevious={() => setPage((current) => Math.max(1, current - 1))}
          onNext={() => setPage((current) => current + 1)}
          onPageSizeChange={changePageSize}
          onManageTags={setTagDialogUser}
          onImpersonate={openImpersonation}
          onEdit={openEdit}
          onDelete={setDeleteTarget}
        />
      </Card>

      <UserFormDialog
        open={dialogOpen}
        editing={Boolean(editing)}
        form={form}
        formError={formError}
        saving={saving}
        statusItems={formStatusItems}
        onFieldChange={setField}
        onSubmit={handleSubmit}
        onCancel={() => setDialogOpen(false)}
        onOpenChange={(open) => {
          if (!saving) {
            handleOpenChange(open);
          }
        }}
      />

      <UserImportDialog open={importOpen} onOpenChange={setImportOpen} onImported={reload} />

      <BulkDeleteUsersDialog
        open={bulkDeleteOpen}
        count={selectedIds.size}
        pending={bulkAction}
        onOpenChange={setBulkDeleteOpen}
        onConfirm={() => void confirmBulkDelete()}
      />

      <DeleteUserDialog
        target={deleteTarget}
        pending={deleting}
        onCancel={() => setDeleteTarget(null)}
        onConfirm={() => void confirmDelete()}
      />

      <UserTagsDialog user={tagDialogUser} tags={tags} onClose={() => setTagDialogUser(null)} />

      <UserImpersonationDialogs
        target={impersonateTarget}
        onClose={() => setImpersonateTarget(null)}
      />
    </div>
  );
}
