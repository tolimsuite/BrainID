import { useState, type FormEvent } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import {
  cancelMigrationJob,
  retryMigrationJob,
  startMigrationJob,
  type MigrationJobDetailView,
  type MigrationJobView
} from '../../../../services/migrations';
import { describeError } from '../../../../utils/errors';
import type { RunMode } from '../model';

type MigrationActionsOptions = {
  reload(): void;
  openDetail(id: string, initial?: MigrationJobDetailView | null): void;
};

export function useMigrationActions({ reload, openDetail }: MigrationActionsOptions) {
  const { t } = useI18n();

  const [runTarget, setRunTarget] = useState<MigrationJobView | null>(null);
  const [runMode, setRunMode] = useState<RunMode>('start');
  const [runPassword, setRunPassword] = useState('');
  const [running, setRunning] = useState(false);
  const [actionJobId, setActionJobId] = useState<string | null>(null);
  const [cancelTarget, setCancelTarget] = useState<MigrationJobView | null>(null);
  const [cancelling, setCancelling] = useState(false);

  async function runJob(job: MigrationJobView, mode: RunMode, password?: string) {
    setActionJobId(job.id);
    try {
      const result =
        mode === 'start'
          ? await startMigrationJob(job.id, password)
          : await retryMigrationJob(job.id, password);
      toast.success(mode === 'start' ? t('migrations.started') : t('migrations.retried'), {
        id: 'migration-run'
      });
      setRunTarget(null);
      openDetail(result.id, result);
      reload();
    } catch (error) {
      toast.error(describeError(error, t('migrations.runFailed')), { id: 'migration-run' });
    } finally {
      setActionJobId(null);
    }
  }

  function handleStart(job: MigrationJobView) {
    if (job.sourceType === 'JDBC') {
      setRunMode('start');
      setRunTarget(job);
      setRunPassword('');
      return;
    }
    void runJob(job, 'start');
  }

  function handleRetry(job: MigrationJobView) {
    if (job.sourceType === 'JDBC') {
      setRunMode('retry');
      setRunTarget(job);
      setRunPassword('');
      return;
    }
    void runJob(job, 'retry');
  }

  async function confirmRun(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!runTarget || running) {
      return;
    }
    if (!runPassword.trim()) {
      toast.error(t('migrations.run.passwordRequired'), { id: 'migration-run' });
      return;
    }
    setRunning(true);
    try {
      await runJob(runTarget, runMode, runPassword.trim());
    } finally {
      setRunning(false);
    }
  }

  function handleRunOpenChange(next: boolean) {
    if (!next && !running) {
      setRunTarget(null);
    }
  }

  function openCancel(job: MigrationJobView) {
    setCancelTarget(job);
  }

  function handleCancelOpenChange(next: boolean) {
    if (!next && !cancelling) {
      setCancelTarget(null);
    }
  }

  async function confirmCancel() {
    if (!cancelTarget || cancelling) {
      return;
    }
    setCancelling(true);
    try {
      await cancelMigrationJob(cancelTarget.id);
      toast.success(t('migrations.cancelled'), { id: 'migration-cancel' });
      setCancelTarget(null);
      reload();
    } catch (error) {
      toast.error(describeError(error, t('migrations.cancelFailed')), {
        id: 'migration-cancel'
      });
    } finally {
      setCancelling(false);
    }
  }

  return {
    runTarget,
    runMode,
    runPassword,
    setRunPassword,
    running,
    actionJobId,
    cancelTarget,
    cancelling,
    handleStart,
    handleRetry,
    confirmRun,
    handleRunOpenChange,
    openCancel,
    handleCancelOpenChange,
    confirmCancel
  };
}
