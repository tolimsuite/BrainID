import { Card } from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useMigrationActions } from '../hooks/use-migration-actions';
import { useMigrationCreate } from '../hooks/use-migration-create';
import { useMigrationDetail } from '../hooks/use-migration-detail';
import { useMigrationJobs } from '../hooks/use-migration-jobs';
import { MigrationCancelDialog } from './migration-cancel-dialog';
import { MigrationCreateDialog } from './migration-create-dialog';
import { MigrationDetailDialog } from './migration-detail-dialog';
import { MigrationRunDialog } from './migration-run-dialog';
import { MigrationRunningDialog } from './migration-running-dialog';
import { MigrationsHeader } from './migrations-toolbar';
import { MigrationsTable } from './migrations-table';

export function MigrationPage() {
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });

  const jobs = useMigrationJobs();
  const detail = useMigrationDetail();
  const create = useMigrationCreate(jobs.reload);
  const actions = useMigrationActions({ reload: jobs.reload, openDetail: detail.openDetail });

  return (
    <div ref={scope} className="space-y-6">
      <MigrationsHeader onRefresh={jobs.reload} onCreate={create.openCreate} />

      <Card className="gap-0 overflow-hidden p-0">
        <MigrationsTable
          rows={jobs.rows}
          loading={jobs.loading}
          failed={jobs.failed}
          page={jobs.page}
          pageSize={jobs.pageSize}
          total={jobs.total}
          totalPage={jobs.totalPage}
          actionJobId={actions.actionJobId}
          onView={(job) => detail.openDetail(job.id)}
          onStart={actions.handleStart}
          onRetry={actions.handleRetry}
          onCancel={actions.openCancel}
          onReload={jobs.reload}
          onPrevious={jobs.goToPreviousPage}
          onNext={jobs.goToNextPage}
          onPageSizeChange={jobs.changePageSize}
        />
      </Card>

      <MigrationCreateDialog
        open={create.open}
        sourceType={create.sourceType}
        form={create.form}
        creating={create.creating}
        onOpenChange={create.handleOpenChange}
        onSourceTypeChange={create.setSourceType}
        onFieldChange={create.setField}
        onSubmit={(event) => void create.handleCreate(event)}
        onCancel={create.close}
      />

      <MigrationDetailDialog
        open={Boolean(detail.jobId)}
        detail={detail.detail}
        loading={detail.loading}
        onClose={detail.closeDetail}
      />

      <MigrationRunDialog
        open={Boolean(actions.runTarget)}
        mode={actions.runMode}
        jobName={actions.runTarget?.name ?? ''}
        password={actions.runPassword}
        running={actions.running}
        onOpenChange={actions.handleRunOpenChange}
        onPasswordChange={actions.setRunPassword}
        onSubmit={(event) => void actions.confirmRun(event)}
        onCancel={() => actions.handleRunOpenChange(false)}
      />

      <MigrationCancelDialog
        open={Boolean(actions.cancelTarget)}
        jobName={actions.cancelTarget?.name ?? ''}
        cancelling={actions.cancelling}
        onOpenChange={actions.handleCancelOpenChange}
        onConfirm={() => void actions.confirmCancel()}
      />

      <MigrationRunningDialog open={Boolean(actions.actionJobId) && !actions.runTarget} />
    </div>
  );
}
