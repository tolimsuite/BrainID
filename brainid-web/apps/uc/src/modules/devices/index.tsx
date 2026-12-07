import { useState } from 'react';

import { ConfirmDialog } from '../../components/confirm-dialog';
import { UcShell } from '../../components/uc-shell';
import { useI18n } from '../../i18n';
import { useSession } from '../../store/session';
import { buildOAuthLogoutUrl } from '../../utils/oauth';
import { totalPagesFor } from '../../utils/pagination';
import { DevicesCard } from './components/devices-card';
import { useTrustedDevices } from './hooks/use-trusted-devices';
import { DEVICES_PAGE_SIZE, deviceLabel } from './model';

export function DevicesPage() {
  const { t } = useI18n();
  const devices = useTrustedDevices();
  const { clear } = useSession();
  const [revokeAllOpen, setRevokeAllOpen] = useState(false);

  const totalPages = totalPagesFor(devices.data?.total ?? 0, DEVICES_PAGE_SIZE);

  async function confirmRevokeAll() {
    setRevokeAllOpen(false);
    const revoked = await devices.revokeAll();
    if (!revoked) {
      return;
    }
    clear();
    const target = buildOAuthLogoutUrl();
    window.location.assign(target ?? '/login');
  }

  return (
    <UcShell>
      <DevicesCard
        data={devices.data}
        loadFailed={devices.loadFailed}
        page={devices.page}
        totalPages={totalPages}
        query={devices.queryDraft}
        state={devices.filters.state}
        revokingAll={devices.revokingAll}
        onQueryChange={devices.setQueryDraft}
        onStateChange={devices.setState}
        onClearFilters={devices.clearFilters}
        onPageChange={devices.setPage}
        onRetry={devices.retry}
        onRevoke={devices.setRevoking}
        onRevokeAll={() => setRevokeAllOpen(true)}
      />

      <ConfirmDialog
        open={devices.revoking !== null}
        title={t('devices.revoke')}
        description={
          devices.revoking
            ? t('devices.revokeConfirm', { name: deviceLabel(devices.revoking) })
            : undefined
        }
        confirmLabel={t('devices.revoke')}
        cancelLabel={t('common.cancel')}
        destructive
        onConfirm={() => devices.revoking && void devices.revoke(devices.revoking)}
        onOpenChange={(open) => !open && devices.setRevoking(null)}
      />

      <ConfirmDialog
        open={revokeAllOpen}
        title={t('devices.revokeAllConfirmTitle')}
        description={t('devices.revokeAllConfirm')}
        confirmLabel={t('devices.revokeAll')}
        cancelLabel={t('common.cancel')}
        destructive
        onConfirm={() => void confirmRevokeAll()}
        onOpenChange={setRevokeAllOpen}
      />
    </UcShell>
  );
}
