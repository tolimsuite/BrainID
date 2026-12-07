import { useState } from 'react';

import { ConfirmDialog } from '../../components/confirm-dialog';
import { UcShell } from '../../components/uc-shell';
import { useI18n } from '../../i18n';
import { PrivacyActionsCard } from './components/privacy-actions-card';
import { PrivacyRequestsCard } from './components/privacy-requests-card';
import { usePrivacyExport } from './hooks/use-privacy-export';
import { usePrivacyRequests } from './hooks/use-privacy-requests';
import { totalPagesFor } from '../../utils/pagination';
import { PRIVACY_PAGE_SIZE } from './model';

export function PrivacyPage() {
  const { t } = useI18n();
  const privacy = usePrivacyRequests();
  const exporter = usePrivacyExport();
  const [deleteOpen, setDeleteOpen] = useState(false);

  const totalPages = totalPagesFor(privacy.data?.total ?? 0, PRIVACY_PAGE_SIZE);

  return (
    <UcShell>
      <div className="space-y-6">
        <PrivacyActionsCard
          exporting={exporter.exporting}
          creating={privacy.creating}
          onExport={() => void exporter.exportData()}
          onRequestExport={() => void privacy.createRequest('EXPORT')}
          onRequestDelete={() => setDeleteOpen(true)}
        />
        <PrivacyRequestsCard
          data={privacy.data}
          loadFailed={privacy.loadFailed}
          page={privacy.page}
          totalPages={totalPages}
          type={privacy.filters.type}
          status={privacy.filters.status}
          onTypeChange={privacy.setType}
          onStatusChange={privacy.setStatus}
          onClearFilters={privacy.clearFilters}
          onPageChange={privacy.setPage}
          onRetry={privacy.retry}
        />
      </div>

      <ConfirmDialog
        open={deleteOpen}
        title={t('privacy.requestDelete')}
        description={t('privacy.deleteConfirm')}
        confirmLabel={t('privacy.requestDelete')}
        cancelLabel={t('common.cancel')}
        destructive
        onConfirm={() => {
          setDeleteOpen(false);
          void privacy.createRequest('DELETE');
        }}
        onOpenChange={setDeleteOpen}
      />
    </UcShell>
  );
}
