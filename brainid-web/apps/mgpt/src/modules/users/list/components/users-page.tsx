import { useEffect, useMemo, useState } from 'react';

import { useNavigate } from '@tanstack/react-router';

import type { UserView } from '@brainid/api-client';
import { Card, toast } from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useI18n } from '../../../../i18n';
import { fetchOrganizationTree } from '../../../../services/organizations';
import { deleteUsers, exportUsers, updateUserStatus } from '../../../../services/users';
import { fetchUserTags, type UserTagView } from '../../../../services/user-tags';
import { downloadBlob } from '../../../../utils/download';
import { describeError } from '../../../../utils/errors';
import { BulkDeleteUsersDialog, DeleteUserDialog } from './user-delete-dialogs';
import { UserImpersonationDialogs } from './user-impersonation-dialogs';
import { UserImportDialog } from './user-import-dialog';
import { UserTagsDialog } from './user-tags-dialog';
import { UsersTable } from './users-table';
import { UsersFilterBar, UsersHeader } from './users-toolbar';
import { ORG_ALL, STATUS_ALL, TAG_ALL, useUsersQuery } from '../hooks/use-users-query';
import {
  buildOrganizationOptions,
  STATUS_ACTIVE,
  STATUS_DISABLED,
  type OrganizationOption
} from '../user-form';

export function IdentityPage() {
  const { t } = useI18n();
  const navigate = useNavigate();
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
    orgFilter,
    loading,
    failed,
    reload,
    submitSearch,
    changeStatusFilter,
    changeTagFilter,
    changeOrgFilter,
    changePageSize
  } = useUsersQuery();

  const [deleteTarget, setDeleteTarget] = useState<UserView | null>(null);
  const [deleting, setDeleting] = useState(false);
  const [selectedIds, setSelectedIds] = useState<Set<string>>(() => new Set());
  const [bulkAction, setBulkAction] = useState(false);
  const [bulkDeleteOpen, setBulkDeleteOpen] = useState(false);
  const [importOpen, setImportOpen] = useState(false);

  const [tags, setTags] = useState<UserTagView[]>([]);
  const [organizationOptions, setOrganizationOptions] = useState<OrganizationOption[]>([]);
  const [exporting, setExporting] = useState(false);
  const [tagDialogUser, setTagDialogUser] = useState<UserView | null>(null);
  const [impersonateTarget, setImpersonateTarget] = useState<UserView | null>(null);

  useEffect(() => {
    setSelectedIds(new Set());
  }, [page, pageSize, search, statusFilter, tagFilter, orgFilter]);

  useEffect(() => {
    let active = true;
    Promise.all([
      fetchUserTags(1, 100).catch(() => null),
      fetchOrganizationTree().catch(() => null)
    ]).then(([tagPage, tree]) => {
      if (!active) {
        return;
      }
      setTags(tagPage?.rows ?? []);
      setOrganizationOptions(buildOrganizationOptions(tree?.nodes ?? []));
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

  const tagFilterItems = useMemo(
    () => [
      { value: TAG_ALL, label: t('users.allTags') },
      ...tags.map((tag) => ({ value: tag.id, label: tag.name }))
    ],
    [t, tags]
  );

  const orgFilterItems = useMemo(
    () => [
      { value: ORG_ALL, label: t('users.allOrganizations') },
      ...organizationOptions.map((option) => ({
        value: option.value,
        label: option.label
      }))
    ],
    [organizationOptions, t]
  );

  function openCreate() {
    void navigate({ to: '/users/list/new' });
  }

  function openEdit(user: UserView) {
    if (!user.id) {
      return;
    }
    void navigate({ to: '/users/list/$userId', params: { userId: user.id } });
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
        tagId: tagFilter === TAG_ALL ? undefined : tagFilter,
        orgId: orgFilter === ORG_ALL ? undefined : orgFilter
      });
      downloadBlob(result.blob, result.fileName || 'users.csv');
      toast.success(t('users.export.success'), { id: 'users-export' });
    } catch (error) {
      toast.error(describeError(error, t('users.export.failed')), { id: 'users-export' });
    } finally {
      setExporting(false);
    }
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
          orgFilter={orgFilter}
          statusItems={statusItems}
          tagFilterItems={tagFilterItems}
          orgFilterItems={orgFilterItems}
          onSearchInputChange={setSearchInput}
          onSearch={submitSearch}
          onStatusFilterChange={changeStatusFilter}
          onTagFilterChange={changeTagFilter}
          onOrgFilterChange={changeOrgFilter}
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
          onImpersonate={setImpersonateTarget}
          onEdit={openEdit}
          onDelete={setDeleteTarget}
        />
      </Card>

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
