import { Card } from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useApplicationDelete } from '../hooks/use-application-delete';
import { useApplicationDialog } from '../hooks/use-application-dialog';
import { useApplicationQuery } from '../hooks/use-application-query';
import { ApplicationDeleteDialog } from './application-delete-dialog';
import { ApplicationDialog } from './application-dialog';
import { ApplicationsFilterBar } from './applications-filter-bar';
import { ApplicationsPagination } from './applications-pagination';
import { ApplicationsTable } from './applications-table';
import { ApplicationsToolbar } from './applications-toolbar';

export function ApplicationPage() {
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const query = useApplicationQuery();
  const dialog = useApplicationDialog({ onSaved: query.reload });
  const removal = useApplicationDelete({
    rowCount: query.rows.length,
    page: query.page,
    onPreviousPage: query.previousPage,
    onReload: query.reload
  });

  return (
    <div ref={scope} className="space-y-6">
      <ApplicationsToolbar
        initializing={dialog.initializing}
        onRefresh={query.reload}
        onCreate={() => void dialog.openCreate()}
      />

      <Card className="gap-0 overflow-hidden p-0">
        <ApplicationsFilterBar
          searchInput={query.searchInput}
          onSearchInputChange={query.setSearchInput}
          onSearch={query.submitSearch}
          statusFilter={query.statusFilter}
          onStatusFilterChange={query.changeStatusFilter}
        />
        <ApplicationsTable
          rows={query.rows}
          loading={query.loading}
          failed={query.failed}
          onRetry={query.reload}
          onEdit={dialog.openEdit}
          onDelete={removal.openDelete}
        />
        <ApplicationsPagination
          page={query.page}
          pageSize={query.pageSize}
          total={query.total}
          totalPage={query.totalPage}
          loading={query.loading}
          onPageSizeChange={query.changePageSize}
          onPrevious={query.previousPage}
          onNext={query.nextPage}
        />
      </Card>

      <ApplicationDialog
        open={dialog.dialogOpen}
        editing={dialog.editing}
        form={dialog.form}
        saving={dialog.saving}
        onOpenChange={dialog.setDialogOpen}
        onFieldChange={dialog.setField}
        onSubmit={dialog.handleSubmit}
      />

      <ApplicationDeleteDialog
        target={removal.deleteTarget}
        deleting={removal.deleting}
        onClose={removal.closeDelete}
        onConfirm={() => void removal.confirmDelete()}
      />
    </div>
  );
}
