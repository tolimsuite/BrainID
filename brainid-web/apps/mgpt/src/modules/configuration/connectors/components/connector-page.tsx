import { Card } from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useConnectorDelete } from '../hooks/use-connector-delete';
import { useConnectorEditor } from '../hooks/use-connector-editor';
import { useConnectorQuery } from '../hooks/use-connector-query';
import { ConnectorDeleteDialog } from './connector-delete-dialog';
import { ConnectorFormDialog } from './connector-form-dialog';
import { ConnectorsFilterBar, ConnectorsHeader } from './connectors-toolbar';
import { ConnectorsTable } from './connectors-table';

export function ConnectorPage() {
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const query = useConnectorQuery();
  const editor = useConnectorEditor(query.reload);
  const deletion = useConnectorDelete({
    rowCount: query.rows.length,
    page: query.page,
    setPage: query.setPage,
    reload: query.reload
  });

  return (
    <div ref={scope} className="space-y-6">
      <ConnectorsHeader onRefresh={query.reload} onCreate={editor.openCreate} />

      <Card className="gap-0 overflow-hidden p-0">
        <ConnectorsFilterBar
          searchInput={query.searchInput}
          statusFilter={query.statusFilter}
          onSearchInputChange={query.setSearchInput}
          onSearch={query.submitSearch}
          onStatusFilterChange={query.changeStatusFilter}
        />

        <ConnectorsTable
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
          onEdit={editor.openEdit}
          onDelete={deletion.setDeleteTarget}
        />
      </Card>

      <ConnectorFormDialog
        open={editor.dialogOpen}
        editing={Boolean(editor.editing)}
        detailLoading={editor.detailLoading}
        form={editor.form}
        saving={editor.saving}
        onFieldChange={editor.setField}
        onSubmit={editor.handleSubmit}
        onCancel={() => editor.setDialogOpen(false)}
        onOpenChange={(open) => {
          if (!editor.saving) {
            editor.handleOpenChange(open);
          }
        }}
      />

      <ConnectorDeleteDialog
        target={deletion.deleteTarget}
        pending={deletion.deleting}
        onCancel={() => deletion.setDeleteTarget(null)}
        onConfirm={() => void deletion.confirmDelete()}
      />
    </div>
  );
}
