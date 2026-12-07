import { useSearch } from '@tanstack/react-router';

import { PlusIcon, RefreshCwIcon } from 'lucide-react';

import { Button, Card } from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useI18n } from '../../../../i18n';
import { useGroupMemberAdd } from '../hooks/use-group-member-add';
import { useGroupMemberList } from '../hooks/use-group-member-list';
import { AddGroupMembersDialog } from './add-group-members-dialog';
import { DeleteGroupMemberDialog } from './delete-group-member-dialog';
import { GroupMemberToolbar } from './group-member-toolbar';
import { GroupMembersPagination } from './group-members-pagination';
import { GroupMembersTable } from './group-members-table';

export function GroupMemberPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const search = useSearch({ strict: false }) as { groupId?: string };
  const list = useGroupMemberList(search.groupId);
  const add = useGroupMemberAdd({
    groups: list.groups,
    groupFilter: list.groupFilter,
    onAdded: list.reload
  });

  return (
    <div ref={scope} className="space-y-6">
      <header className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="font-heading text-2xl font-semibold">{t('groupMembers.title')}</h1>
        <div className="flex items-center gap-2">
          <Button type="button" variant="outline" size="sm" onClick={list.reload}>
            <RefreshCwIcon className="size-3.5" />
            {t('groupMembers.refresh')}
          </Button>
          <Button type="button" size="sm" onClick={add.openDialog}>
            <PlusIcon className="size-3.5" />
            {t('groupMembers.add')}
          </Button>
        </div>
      </header>

      <Card className="gap-0 overflow-hidden p-0">
        <GroupMemberToolbar
          searchInput={list.searchInput}
          groupFilter={list.groupFilter}
          groupItems={list.groupItems}
          onSearchInputChange={list.setSearchInput}
          onSearch={list.handleSearch}
          onGroupFilterChange={list.changeGroupFilter}
        />

        <GroupMembersTable
          rows={list.rows}
          loading={list.loading}
          failed={list.failed}
          onRetry={list.reload}
          onDelete={list.requestDelete}
        />

        <GroupMembersPagination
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

      <AddGroupMembersDialog
        open={add.open}
        adding={add.adding}
        groupId={add.groupId}
        groupItems={list.groupItems}
        candidateSearch={add.candidateSearch}
        candidates={add.candidates}
        candidatesLoading={add.candidatesLoading}
        selected={add.selected}
        onGroupChange={add.changeGroup}
        onCandidateSearchChange={add.setCandidateSearch}
        onToggleCandidate={add.toggleCandidate}
        onSubmit={add.submit}
        onOpenChange={add.handleOpenChange}
        onClose={add.closeDialog}
      />

      <DeleteGroupMemberDialog
        target={list.deleteTarget}
        deleting={list.deleting}
        onConfirm={list.confirmDelete}
        onClose={list.closeDelete}
      />
    </div>
  );
}
