import { useState } from 'react';

import { Card, CardContent, CardDescription, CardHeader, Skeleton } from '@brainid/share-ui';

import { ConfirmDialog } from '../../components/confirm-dialog';
import { UcShell } from '../../components/uc-shell';
import { useI18n } from '../../i18n';
import { AppPasswordLoadError } from './components/app-password-load-error';
import { AppPasswordPanel } from './components/app-password-panel';
import { ProtectedAppsForm } from './components/protected-apps-form';
import { useAppPasswordStatus } from './hooks/use-app-password-status';
import { useClearAppPassword } from './hooks/use-clear-app-password';
import { useProtectedApps } from './hooks/use-protected-apps';

export function AppPasswordPage() {
  const { t } = useI18n();
  const status = useAppPasswordStatus();
  const clearing = useClearAppPassword({ applyStatus: status.applyStatus });
  const protectedApps = useProtectedApps({
    protectedText: status.protectedText,
    applyStatus: status.applyStatus
  });
  const [clearOpen, setClearOpen] = useState(false);

  function confirmClear() {
    setClearOpen(false);
    void clearing.clear();
  }

  return (
    <UcShell>
      <div className="space-y-6">
        <Card>
          <CardHeader>
            <h1 className="font-heading text-2xl font-semibold">{t('appPassword.title')}</h1>
            <CardDescription>{t('appPassword.description')}</CardDescription>
          </CardHeader>
          <CardContent className="space-y-6">
            {status.loadFailed ? (
              <AppPasswordLoadError message={t('appPassword.loadFailed')} onRetry={status.retry} />
            ) : !status.status ? (
              <Skeleton className="h-32 w-full" />
            ) : (
              <AppPasswordPanel
                status={status.status}
                clearing={clearing.clearing}
                applyStatus={status.applyStatus}
                onRequestClear={() => setClearOpen(true)}
              />
            )}
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <h2 className="font-heading text-xl font-semibold">
              {t('appPassword.protectedTitle')}
            </h2>
            <CardDescription>{t('appPassword.protectedDescription')}</CardDescription>
          </CardHeader>
          <CardContent>
            {status.loadFailed || !status.status ? null : (
              <ProtectedAppsForm
                value={status.protectedText}
                saving={protectedApps.saving}
                onChange={status.setProtectedText}
                onSubmit={protectedApps.submit}
              />
            )}
          </CardContent>
        </Card>
      </div>

      <ConfirmDialog
        open={clearOpen}
        title={t('appPassword.clear')}
        description={t('appPassword.clearConfirm')}
        confirmLabel={t('appPassword.clear')}
        cancelLabel={t('common.cancel')}
        destructive
        onConfirm={confirmClear}
        onOpenChange={setClearOpen}
      />
    </UcShell>
  );
}
