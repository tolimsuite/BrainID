import {
  Button,
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  Skeleton
} from '@brainid/share-ui';

import { ConfirmDialog } from '../../components/confirm-dialog';
import { UcShell } from '../../components/uc-shell';
import { useI18n } from '../../i18n';
import { MfaDisablePanel } from './components/mfa-disable-panel';
import { MfaRecoveryCard } from './components/mfa-recovery-card';
import { MfaSetupPanel } from './components/mfa-setup-panel';
import { MfaStatusSummary } from './components/mfa-status-summary';
import { useMfaSettings } from './hooks/use-mfa-settings';

export function MfaPage() {
  const { t } = useI18n();
  const {
    status,
    setup,
    code,
    password,
    busy,
    confirmDisable,
    loadFailed,
    retry,
    setCode,
    setPassword,
    setConfirmDisable,
    generate,
    bind,
    disable,
    copySecret
  } = useMfaSettings();

  return (
    <UcShell>
      <div className="space-y-6">
        <Card>
          <CardHeader>
            <h1 className="font-heading text-2xl font-semibold">{t('mfa.title')}</h1>
            <CardDescription>{t('mfa.description')}</CardDescription>
          </CardHeader>
          <CardContent className="space-y-6">
            {loadFailed ? (
              <div
                role="alert"
                className="flex flex-col items-start gap-3 rounded-lg border border-destructive/30 bg-destructive/10 p-4 text-sm text-destructive sm:flex-row sm:items-center sm:justify-between"
              >
                <span>{t('mfa.loadFailed')}</span>
                <Button type="button" variant="outline" size="sm" onClick={retry}>
                  {t('common.retry')}
                </Button>
              </div>
            ) : !status ? (
              <Skeleton className="h-9 w-48" />
            ) : (
              <>
                <MfaStatusSummary status={status} />

                {status.totpEnabled ? (
                  <MfaDisablePanel
                    password={password}
                    busy={busy}
                    onPasswordChange={setPassword}
                    onRequestDisable={() => setConfirmDisable(true)}
                  />
                ) : setup ? (
                  <MfaSetupPanel
                    setup={setup}
                    digits={status.digits}
                    code={code}
                    password={password}
                    busy={busy}
                    onCodeChange={setCode}
                    onPasswordChange={setPassword}
                    onCopySecret={() => void copySecret()}
                    onBind={() => void bind()}
                  />
                ) : (
                  <Button
                    type="button"
                    variant="brand"
                    disabled={busy}
                    onClick={() => void generate()}
                  >
                    {t('mfa.generate')}
                  </Button>
                )}
              </>
            )}
          </CardContent>
        </Card>

        {!loadFailed && status ? <MfaRecoveryCard status={status} /> : null}
      </div>

      <ConfirmDialog
        open={confirmDisable}
        title={t('mfa.disable')}
        description={t('mfa.disableConfirm')}
        confirmLabel={t('mfa.disable')}
        cancelLabel={t('common.cancel')}
        destructive
        onConfirm={() => void disable()}
        onOpenChange={setConfirmDisable}
      />
    </UcShell>
  );
}
