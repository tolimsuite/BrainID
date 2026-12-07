import { PlusIcon, RefreshCwIcon, Trash2Icon } from 'lucide-react';

import {
  Button,
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  Skeleton
} from '@brainid/share-ui';

import { ConfirmDialog } from '../../../components/confirm-dialog';
import { useI18n } from '../../../i18n';
import type { MfaStatus } from '../../../utils/uc-api';
import { useMfaRecovery } from '../hooks/use-mfa-recovery';
import { MfaRecoveryDialog } from './mfa-recovery-dialog';

export function MfaRecoveryCard({ status }: { status: MfaStatus }) {
  const { t } = useI18n();
  const recovery = useMfaRecovery(status);
  const secondFactorEnabled = status.totpEnabled || Boolean(status.hotpEnabled);
  const hasCodes = recovery.remaining !== null && recovery.remaining > 0;

  return (
    <>
      <Card>
        <CardHeader>
          <h2 className="font-heading text-xl font-semibold">{t('mfa.recovery')}</h2>
          <CardDescription>{t('mfa.recoveryDescription')}</CardDescription>
        </CardHeader>
        <CardContent className="space-y-4">
          <div role="status" aria-live="polite" className="text-sm text-muted-foreground">
            {recovery.remaining === null ? (
              <>
                <span className="sr-only">{t('common.loading')}</span>
                <Skeleton className="h-5 w-40" aria-hidden />
              </>
            ) : hasCodes ? (
              <p>{t('mfa.recoveryRemaining', { count: recovery.remaining })}</p>
            ) : (
              <p>{t('mfa.recoveryNone')}</p>
            )}
          </div>

          {secondFactorEnabled ? null : (
            <p className="text-sm text-muted-foreground">{t('mfa.disabled')}</p>
          )}

          <div className="flex flex-wrap gap-2">
            {hasCodes ? (
              <>
                <Button
                  type="button"
                  variant="outline"
                  disabled={recovery.busy || !secondFactorEnabled}
                  onClick={() => void recovery.generateRecovery()}
                >
                  <RefreshCwIcon className="size-4" aria-hidden />
                  {t('mfa.regenerateRecovery')}
                </Button>
                <Button
                  type="button"
                  variant="destructive-solid"
                  disabled={recovery.busy}
                  onClick={() => recovery.setConfirmRevoke(true)}
                >
                  <Trash2Icon className="size-4" aria-hidden />
                  {t('mfa.revokeRecovery')}
                </Button>
              </>
            ) : (
              <Button
                type="button"
                variant="brand"
                disabled={recovery.busy || recovery.remaining === null || !secondFactorEnabled}
                onClick={() => void recovery.generateRecovery()}
              >
                <PlusIcon className="size-4" aria-hidden />
                {t('mfa.generateRecovery')}
              </Button>
            )}
          </div>
        </CardContent>
      </Card>

      <MfaRecoveryDialog
        codes={recovery.codes}
        onClose={recovery.closeCodes}
        onCopy={() => void recovery.copyCodes()}
        onDownload={recovery.downloadCodes}
      />

      <ConfirmDialog
        open={recovery.confirmRevoke}
        title={t('mfa.revokeRecovery')}
        description={t('mfa.recoveryRevokeConfirm')}
        confirmLabel={t('mfa.revokeRecovery')}
        cancelLabel={t('common.cancel')}
        destructive
        onConfirm={() => {
          recovery.setConfirmRevoke(false);
          void recovery.revokeRecovery();
        }}
        onOpenChange={recovery.setConfirmRevoke}
      />
    </>
  );
}
