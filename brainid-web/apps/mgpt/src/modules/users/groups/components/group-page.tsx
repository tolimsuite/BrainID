import { useNavigate } from '@tanstack/react-router';

import { PlusIcon, RefreshCwIcon } from 'lucide-react';

import { Button, Card } from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useI18n } from '../../../../i18n';
import { useGroupForm } from '../hooks/use-group-form';
import { useGroups } from '../hooks/use-groups';
import { DeleteGroupDialog } from './delete-group-dialog';
import { GroupFormDialog } from './group-form-dialog';
import { GroupTable } from './group-table';
import { GroupToolbar } from './group-toolbar';
import { GroupsPagination } from './groups-pagination';

export function GroupPage() {
  const { t } = useI18n();
  const navigate = useNavigate();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const list = useGroups();
  const form = useGroupForm(list.reload);

  return (
    <div ref={scope} className="space-y-6">
      <header className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="font-heading text-2xl font-semibold">{t('groups.title')}</h1>
        <div className="flex items-center gap-2">
          <Button type="button" variant="outline" size="sm" onClick={list.reload}>
            <RefreshCwIcon className="size-3.5" />
            {t('groups.refresh')}
          </Button>
          <Button type="button" size="sm" onClick={form.openCreate}>
            <PlusIcon className="size-3.5" />
            {t('groups.create')}
          </Button>
        </div>
      </header>

      <Card className="gap-0 overflow-hidden p-0">
        <GroupToolbar
          searchInput={list.searchInput}
          onSearchInputChange={list.setSearchInput}
          onSearch={list.handleSearch}
        />

        <GroupTable
          rows={list.rows}
          loading={list.loading}
          failed={list.failed}
          onRetry={list.reload}
          onManageMembers={(group) =>
            group.id && void navigate({ to: '/users/group-members', search: { groupId: group.id } })
          }
          onEdit={form.openEdit}
          onDelete={list.requestDelete}
        />

        <GroupsPagination
          page={list.page}
          pageSize={list.pageSize}
          total={list.total}
          totalPage={list.totalPage}
          loading={list.loading}
          onPageSizeChange={list.changePageSize}
          onPrevious={list.goToPreviousPage}
          onNext={list.goToNextPage}
        />
      </Card>

      <GroupFormDialog
        open={form.open}
        editing={form.editing}
        form={form.form}
        statusItems={form.statusItems}
        categoryItems={form.categoryItems}
        parentItems={form.parentItems}
        organizationOptions={form.organizationOptions}
        saving={form.saving}
        onFieldChange={form.setField}
        onSubmit={form.submit}
        onOpenChange={form.handleOpenChange}
        onClose={form.closeDialog}
      />

      <DeleteGroupDialog
        target={list.deleteTarget}
        deleting={list.deleting}
        onConfirm={list.confirmDelete}
        onClose={list.closeDelete}
      />
    </div>
  );
}
