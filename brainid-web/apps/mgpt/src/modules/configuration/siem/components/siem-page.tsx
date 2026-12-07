import { Card } from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useSiemDeleteDialog } from '../hooks/use-siem-delete-dialog';
import { useSiemTargetDialog } from '../hooks/use-siem-target-dialog';
import { useSiemTargets } from '../hooks/use-siem-targets';
import { useSiemTestDialog } from '../hooks/use-siem-test-dialog';
import { SiemDeleteDialog } from './siem-delete-dialog';
import { SiemPagination } from './siem-pagination';
import { SiemTable } from './siem-table';
import { SiemTargetDialog } from './siem-target-dialog';
import { SiemTestDialog } from './siem-test-dialog';
import { SiemToolbar } from './siem-toolbar';

export function SiemPage() {
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const targets = useSiemTargets();
  const dialog = useSiemTargetDialog({ onSaved: targets.reload });
  const test = useSiemTestDialog();
  const removal = useSiemDeleteDialog({
    rowCount: targets.rows.length,
    page: targets.page,
    onPreviousPage: targets.previousPage,
    onReload: targets.reload
  });

  return (
    <div ref={scope} className="space-y-6">
      <SiemToolbar onRefresh={targets.reload} onCreate={dialog.openCreate} />

      <Card className="gap-0 overflow-hidden p-0">
        <SiemTable
          rows={targets.rows}
          loading={targets.loading}
          failed={targets.failed}
          onRetry={targets.reload}
          onTest={test.openTest}
          onEdit={dialog.openEdit}
          onDelete={removal.openDelete}
        />
        <SiemPagination
          page={targets.page}
          pageSize={targets.pageSize}
          total={targets.total}
          totalPage={targets.totalPage}
          loading={targets.loading}
          onPageSizeChange={targets.changePageSize}
          onPrevious={targets.previousPage}
          onNext={targets.nextPage}
        />
      </Card>

      <SiemTargetDialog
        open={dialog.dialogOpen}
        editing={dialog.editing}
        form={dialog.form}
        saving={dialog.saving}
        onOpenChange={dialog.setDialogOpen}
        onFieldChange={dialog.setField}
        onSubmit={dialog.handleSubmit}
      />

      <SiemTestDialog
        target={test.testTarget}
        testing={test.testing}
        onClose={test.closeTest}
        onConfirm={() => void test.confirmTest()}
      />

      <SiemDeleteDialog
        target={removal.deleteTarget}
        deleting={removal.deleting}
        onClose={removal.closeDelete}
        onConfirm={() => void removal.confirmDelete()}
      />
    </div>
  );
}
