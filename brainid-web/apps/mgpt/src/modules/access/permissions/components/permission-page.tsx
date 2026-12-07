import { Card } from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { usePermissionDelete } from '../hooks/use-permission-delete';
import { usePermissionEditor } from '../hooks/use-permission-editor';
import { usePermissionQuery } from '../hooks/use-permission-query';
import { PermissionDeleteDialog } from './permission-delete-dialog';
import { PermissionFormDialog } from './permission-form-dialog';
import { PermissionsFilterBar, PermissionsHeader } from './permissions-toolbar';
import { PermissionsTable } from './permissions-table';

export function PermissionPage() {
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const query = usePermissionQuery();
  const editor = usePermissionEditor({
    appId: query.appId,
    appName: query.selectedApp?.appName ?? '',
    reload: query.reload
  });
  const deletion = usePermissionDelete({
    rowCount: query.rows.length,
    page: query.page,
    setPage: query.setPage,
    reload: query.reload
  });

  return (
    <div ref={scope} className="space-y-6">
      <PermissionsHeader onRefresh={query.reload} onCreate={editor.openCreate} />

      <Card className="gap-0 overflow-hidden p-0">
        <PermissionsFilterBar
          searchInput={query.searchInput}
          appId={query.appId}
          typeFilter={query.typeFilter}
          appItems={query.appItems}
          onSearchInputChange={query.setSearchInput}
          onSearch={query.submitSearch}
          onAppChange={query.changeAppId}
          onTypeFilterChange={query.changeTypeFilter}
        />

        <PermissionsTable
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

      <PermissionFormDialog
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

      <PermissionDeleteDialog
        target={deletion.deleteTarget}
        pending={deletion.deleting}
        onCancel={() => deletion.setDeleteTarget(null)}
        onConfirm={() => void deletion.confirmDelete()}
      />
    </div>
  );
}
