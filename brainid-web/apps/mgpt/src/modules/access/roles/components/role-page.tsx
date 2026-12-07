import { Card } from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useRoleDelete } from '../hooks/use-role-delete';
import { useRoleEditor } from '../hooks/use-role-editor';
import { useRoleMembers } from '../hooks/use-role-members';
import { useRoleQuery } from '../hooks/use-role-query';
import { RoleDeleteDialog } from './role-delete-dialog';
import { RoleFormDialog } from './role-form-dialog';
import { RoleMembersDialog } from './role-members-dialog';
import { RolesFilterBar, RolesHeader } from './roles-toolbar';
import { RolesTable } from './roles-table';

export function RolePage() {
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const query = useRoleQuery();
  const editor = useRoleEditor(query.reload);
  const deletion = useRoleDelete({
    rowCount: query.rows.length,
    page: query.page,
    setPage: query.setPage,
    reload: query.reload
  });
  const members = useRoleMembers();

  return (
    <div ref={scope} className="space-y-6">
      <RolesHeader onRefresh={query.reload} onCreate={editor.openCreate} />

      <Card className="gap-0 overflow-hidden p-0">
        <RolesFilterBar
          searchInput={query.searchInput}
          statusFilter={query.statusFilter}
          onSearchInputChange={query.setSearchInput}
          onSearch={query.submitSearch}
          onStatusFilterChange={query.changeStatusFilter}
        />

        <RolesTable
          rows={query.rows}
          loading={query.loading}
          failed={query.failed}
          page={query.page}
          pageSize={query.pageSize}
          total={query.total}
          totalPage={query.totalPage}
          onRetry={query.reload}
          onPrevious={query.previousPage}
          onNext={query.nextPage}
          onPageSizeChange={query.changePageSize}
          onOpenMembers={members.openMembers}
          onEdit={editor.openEdit}
          onDelete={deletion.setDeleteTarget}
        />
      </Card>

      <RoleFormDialog
        open={editor.dialogOpen}
        editing={Boolean(editor.editing)}
        form={editor.form}
        saving={editor.saving}
        onFieldChange={editor.setField}
        onSubmit={editor.handleSubmit}
        onCancel={() => editor.setDialogOpen(false)}
        onOpenChange={(open) => {
          if (!editor.saving) {
            editor.setDialogOpen(open);
          }
        }}
      />

      <RoleMembersDialog
        role={members.memberRole}
        members={members.members}
        membersLoading={members.membersLoading}
        candidates={members.candidates}
        candidatesLoading={members.candidatesLoading}
        candidateSearch={members.candidateSearch}
        selectedCandidates={members.selectedCandidates}
        memberAction={members.memberAction}
        onCandidateSearchChange={members.setCandidateSearch}
        onToggleCandidate={members.toggleCandidate}
        onAddMembers={() => void members.addMembers()}
        onRemoveMember={(member) => void members.removeMember(member)}
        onClose={members.closeMembers}
      />

      <RoleDeleteDialog
        target={deletion.deleteTarget}
        pending={deletion.deleting}
        onCancel={() => deletion.setDeleteTarget(null)}
        onConfirm={() => void deletion.confirmDelete()}
      />
    </div>
  );
}
