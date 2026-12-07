import { PlusIcon, RefreshCwIcon } from 'lucide-react';

import { Button, Card } from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useI18n } from '../../../../i18n';
import { useSessionPolicies } from '../hooks/use-session-policies';
import { useSessionPolicyForm } from '../hooks/use-session-policy-form';
import { DeleteSessionPolicyDialog } from './delete-session-policy-dialog';
import { SessionPoliciesPagination } from './session-policies-pagination';
import { SessionPolicyFormDialog } from './session-policy-form-dialog';
import { SessionPolicyTable } from './session-policy-table';

export function SessionPolicyPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const list = useSessionPolicies();
  const form = useSessionPolicyForm(list.reload);

  return (
    <div ref={scope} className="space-y-6">
      <header className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="font-heading text-2xl font-semibold">{t('sessionPolicies.title')}</h1>
        <div className="flex items-center gap-2">
          <Button type="button" variant="outline" size="sm" onClick={list.reload}>
            <RefreshCwIcon className="size-3.5" />
            {t('sessionPolicies.refresh')}
          </Button>
          <Button type="button" size="sm" onClick={form.openCreate}>
            <PlusIcon className="size-3.5" />
            {t('sessionPolicies.create')}
          </Button>
        </div>
      </header>

      <Card className="gap-0 overflow-hidden p-0">
        <SessionPolicyTable
          rows={list.rows}
          loading={list.loading}
          failed={list.failed}
          onRetry={list.reload}
          onEdit={form.openEdit}
          onDelete={list.requestDelete}
        />

        <SessionPoliciesPagination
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

      <SessionPolicyFormDialog
        open={form.open}
        editing={form.editing}
        form={form.form}
        statusItems={form.statusItems}
        saving={form.saving}
        onFieldChange={form.setField}
        onSubmit={form.submit}
        onOpenChange={form.handleOpenChange}
        onClose={form.closeDialog}
      />

      <DeleteSessionPolicyDialog
        target={list.deleteTarget}
        deleting={list.deleting}
        onConfirm={list.confirmDelete}
        onClose={list.closeDelete}
      />
    </div>
  );
}
