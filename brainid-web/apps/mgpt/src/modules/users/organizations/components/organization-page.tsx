import { useNavigate } from '@tanstack/react-router';

import type { OrganizationView } from '@brainid/api-client';
import { Card } from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useOrganizationDelete } from '../hooks/use-organization-delete';
import { useOrganizationTree } from '../hooks/use-organization-tree';
import { useOrganizationsQuery } from '../hooks/use-organizations-query';
import { OrganizationDeleteDialog } from './organization-delete-dialog';
import { OrganizationsFilterBar, OrganizationsHeader } from './organizations-toolbar';
import { OrganizationsTable } from './organizations-table';

export function OrganizationPage() {
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const navigate = useNavigate();

  const organizations = useOrganizationsQuery();
  const tree = useOrganizationTree(organizations.rows, organizations.treeNodes);
  const removal = useOrganizationDelete({
    rowCount: organizations.rows.length,
    page: organizations.page,
    goToPreviousPage: organizations.goToPreviousPage,
    reload: organizations.reload
  });

  function openCreate() {
    void navigate({ to: '/users/organizations/new' });
  }

  function openEdit(organization: OrganizationView) {
    if (!organization.id) {
      return;
    }
    void navigate({
      to: '/users/organizations/$orgId',
      params: { orgId: organization.id }
    });
  }

  return (
    <div ref={scope} className="space-y-6">
      <OrganizationsHeader onRefresh={organizations.reload} onCreate={openCreate} />

      <Card className="gap-0 overflow-hidden p-0">
        <OrganizationsFilterBar
          searchInput={organizations.searchInput}
          onSearchInputChange={organizations.setSearchInput}
          onSearch={organizations.submitSearch}
        />

        <OrganizationsTable
          rows={tree.visibleRows}
          rowsByParent={tree.rowsByParent}
          depthByOrgId={tree.depthByOrgId}
          collapsedKeys={tree.collapsedKeys}
          loading={organizations.loading}
          failed={organizations.failed}
          page={organizations.page}
          pageSize={organizations.pageSize}
          total={organizations.total}
          totalPage={organizations.totalPage}
          onToggleCollapsed={tree.toggleCollapsed}
          onEdit={openEdit}
          onDelete={removal.openDelete}
          onRetry={organizations.reload}
          onPrevious={organizations.goToPreviousPage}
          onNext={organizations.goToNextPage}
          onPageSizeChange={organizations.changePageSize}
        />
      </Card>

      <OrganizationDeleteDialog
        target={removal.deleteTarget}
        deleting={removal.deleting}
        onOpenChange={removal.onOpenChange}
        onConfirm={() => void removal.confirmDelete()}
      />
    </div>
  );
}
