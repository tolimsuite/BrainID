import { useMemo, useState, type FormEvent } from 'react';

import type { Synchronizer } from '@brainid/api-client';
import { Card, toast } from '@brainid/share-ui';

import { useDiscardGuard } from '../../hooks/use-discard-guard';
import { useGsapReveal } from '../../hooks/use-gsap-reveal';
import { useI18n } from '../../i18n';
import {
  createSynchronizer,
  deleteSynchronizers,
  fetchSynchronizer,
  runSynchronizer,
  updateSynchronizer
} from '../../services/synchronizers';
import { describeError } from '../../utils/errors';
import { DeleteSynchronizerDialog, RunSynchronizerDialog } from './components/synchronizer-dialogs';
import { SynchronizerFormDialog } from './components/synchronizer-form-dialog';
import { SynchronizersTable } from './components/synchronizers-table';
import { SynchronizersFilterBar, SynchronizersHeader } from './components/synchronizers-toolbar';
import {
  SOURCE_TYPE_ALL,
  STATUS_ALL,
  useSynchronizersQuery
} from './hooks/use-synchronizers-query';
import { SERVICE_OPTIONS, SOURCE_TYPE_OPTIONS } from './synchronizer-options';
import {
  emptyForm,
  STATUS_ACTIVE,
  STATUS_DISABLED,
  toForm,
  type FormState
} from './synchronizer-form';

export function SynchronizationPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const {
    rows,
    total,
    totalPage,
    page,
    pageSize,
    setPage,
    searchInput,
    setSearchInput,
    sourceTypeFilter,
    statusFilter,
    loading,
    failed,
    reload,
    submitSearch,
    changeSourceTypeFilter,
    changeStatusFilter,
    changePageSize
  } = useSynchronizersQuery();

  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<Synchronizer | null>(null);
  const [detailLoading, setDetailLoading] = useState(false);
  const [form, setForm] = useState<FormState>(() => emptyForm());
  const [saving, setSaving] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<Synchronizer | null>(null);
  const [deleting, setDeleting] = useState(false);
  const [runTarget, setRunTarget] = useState<Synchronizer | null>(null);
  const [running, setRunning] = useState(false);
  const { markClean, handleOpenChange } = useDiscardGuard(form, dialogOpen, setDialogOpen, t);

  const sourceTypeItems = useMemo(
    () => [
      { value: SOURCE_TYPE_ALL, label: t('synchronizers.sourceTypes.all') },
      ...SOURCE_TYPE_OPTIONS.map((item) => ({ value: item.value, label: t(item.labelKey) }))
    ],
    [t]
  );

  const statusItems = useMemo(
    () => [
      { value: STATUS_ALL, label: t('synchronizers.status.all') },
      { value: STATUS_ACTIVE, label: t('synchronizers.status.active') },
      { value: STATUS_DISABLED, label: t('synchronizers.status.disabled') }
    ],
    [t]
  );

  const formStatusItems = useMemo(
    () => [
      { value: STATUS_ACTIVE, label: t('synchronizers.status.active') },
      { value: STATUS_DISABLED, label: t('synchronizers.status.disabled') }
    ],
    [t]
  );

  const formSourceTypeItems = useMemo(() => {
    const items = SOURCE_TYPE_OPTIONS.map((item) => ({
      value: item.value,
      label: t(item.labelKey)
    }));
    if (form.sourceType && !items.some((item) => item.value === form.sourceType)) {
      items.push({ value: form.sourceType, label: form.sourceType });
    }
    return items;
  }, [form.sourceType, t]);

  const formServiceItems = useMemo(() => {
    const items = SERVICE_OPTIONS.map((item) => ({
      value: item.value,
      label: t(item.labelKey)
    }));
    if (form.service && !items.some((item) => item.value === form.service)) {
      items.push({ value: form.service, label: form.service });
    }
    return items;
  }, [form.service, t]);

  function setField<K extends keyof FormState>(key: K, value: FormState[K]) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  function openCreate() {
    const next = emptyForm();
    setEditing(null);
    setForm(next);
    markClean(next);
    setDialogOpen(true);
  }

  function openEdit(synchronizer: Synchronizer) {
    setEditing(synchronizer);
    const initial = toForm(synchronizer);
    setForm(initial);
    markClean(initial);
    setDialogOpen(true);
    if (!synchronizer.id) {
      return;
    }
    setDetailLoading(true);
    fetchSynchronizer(synchronizer.id)
      .then((detail) => {
        const next = toForm(detail);
        setForm(next);
        markClean(next);
      })
      .catch((error) => {
        toast.error(describeError(error, t('synchronizers.detailFailed')), {
          id: 'synchronizer-detail'
        });
      })
      .finally(() => setDetailLoading(false));
  }

  function buildPayload(): Synchronizer {
    const name = form.name.trim();
    if (!name) {
      throw new Error(t('synchronizers.form.nameRequired'));
    }
    const service = form.service.trim();
    if (!service) {
      throw new Error(t('synchronizers.form.serviceRequired'));
    }

    return {
      id: form.id,
      name,
      sourceType: form.sourceType || undefined,
      service,
      scheduler: form.scheduler.trim() || undefined,
      status: form.status,
      description: form.description.trim() || undefined,
      providerUrl: form.providerUrl.trim() || undefined,
      driverClass: form.driverClass.trim() || undefined,
      principal: form.principal.trim() || undefined,
      credentials: form.credentials.trim() || undefined,
      msadDomain: form.msadDomain.trim() || undefined,
      sslSwitch: form.sslSwitch ? '1' : '0',
      trustStore: form.trustStore.trim() || undefined,
      trustStorePassword: form.trustStorePassword.trim() || undefined,
      userBasedn: form.userBasedn.trim() || undefined,
      userFilters: form.userFilters.trim() || undefined,
      orgBasedn: form.orgBasedn.trim() || undefined,
      orgFilters: form.orgFilters.trim() || undefined
    };
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving || detailLoading) {
      return;
    }

    let payload: Synchronizer;
    try {
      payload = buildPayload();
    } catch (error) {
      toast.error(describeError(error, t('synchronizers.saveFailed')), {
        id: 'synchronizer-save'
      });
      return;
    }

    setSaving(true);
    try {
      if (editing) {
        await updateSynchronizer(payload);
        toast.success(t('synchronizers.updated'), { id: 'synchronizer-save' });
      } else {
        await createSynchronizer(payload);
        toast.success(t('synchronizers.created'), { id: 'synchronizer-save' });
      }
      setDialogOpen(false);
      reload();
    } catch (error) {
      toast.error(describeError(error, t('synchronizers.saveFailed')), {
        id: 'synchronizer-save'
      });
    } finally {
      setSaving(false);
    }
  }

  async function confirmDelete() {
    if (!deleteTarget || deleting) {
      return;
    }
    setDeleting(true);
    try {
      await deleteSynchronizers(deleteTarget.id ? [deleteTarget.id] : []);
      toast.success(t('synchronizers.deleted'), { id: 'synchronizer-delete' });
      setDeleteTarget(null);
      if (rows.length === 1 && page > 1) {
        setPage((current) => current - 1);
      } else {
        reload();
      }
    } catch (error) {
      toast.error(describeError(error, t('synchronizers.deleteFailed')), {
        id: 'synchronizer-delete'
      });
    } finally {
      setDeleting(false);
    }
  }

  async function confirmRun() {
    if (!runTarget?.id || running) {
      return;
    }
    setRunning(true);
    try {
      await runSynchronizer(runTarget.id);
      toast.success(t('synchronizers.runStarted'), { id: 'synchronizer-run' });
      setRunTarget(null);
      reload();
    } catch (error) {
      toast.error(describeError(error, t('synchronizers.runFailed')), {
        id: 'synchronizer-run'
      });
    } finally {
      setRunning(false);
    }
  }

  return (
    <div ref={scope} className="space-y-6">
      <SynchronizersHeader onRefresh={reload} onCreate={openCreate} />

      <Card className="gap-0 overflow-hidden p-0">
        <SynchronizersFilterBar
          searchInput={searchInput}
          sourceTypeFilter={sourceTypeFilter}
          statusFilter={statusFilter}
          sourceTypeItems={sourceTypeItems}
          statusItems={statusItems}
          onSearchInputChange={setSearchInput}
          onSearch={submitSearch}
          onSourceTypeFilterChange={changeSourceTypeFilter}
          onStatusFilterChange={changeStatusFilter}
        />

        <SynchronizersTable
          rows={rows}
          loading={loading}
          failed={failed}
          sourceTypeItems={sourceTypeItems}
          page={page}
          pageSize={pageSize}
          total={total}
          totalPage={totalPage}
          onRetry={reload}
          onPrevious={() => setPage((current) => Math.max(1, current - 1))}
          onNext={() => setPage((current) => current + 1)}
          onPageSizeChange={changePageSize}
          onRun={setRunTarget}
          onEdit={openEdit}
          onDelete={setDeleteTarget}
        />
      </Card>

      <SynchronizerFormDialog
        open={dialogOpen}
        editing={Boolean(editing)}
        saving={saving}
        detailLoading={detailLoading}
        form={form}
        sourceTypeItems={formSourceTypeItems}
        serviceItems={formServiceItems}
        statusItems={formStatusItems}
        onFieldChange={setField}
        onSubmit={handleSubmit}
        onCancel={() => setDialogOpen(false)}
        onOpenChange={(open) => {
          if (!saving) {
            handleOpenChange(open);
          }
        }}
      />

      <RunSynchronizerDialog
        target={runTarget}
        pending={running}
        onDismiss={() => setRunTarget(null)}
        onConfirm={() => void confirmRun()}
      />

      <DeleteSynchronizerDialog
        target={deleteTarget}
        pending={deleting}
        onDismiss={() => setDeleteTarget(null)}
        onConfirm={() => void confirmDelete()}
      />
    </div>
  );
}
