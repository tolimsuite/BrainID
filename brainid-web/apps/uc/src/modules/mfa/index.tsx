import { useEffect, useState } from 'react';

import QRCode from 'qrcode';

import {
  Badge,
  Button,
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
  Field,
  FieldLabel,
  Input,
  Skeleton,
  toast
} from '@brainid/share-ui';

import { ConfirmDialog } from '../../components/confirm-dialog';
import { UcShell } from '../../components/uc-shell';
import { useI18n } from '../../i18n';
import { describeError } from '../../utils/errors';
import { ucApi, type MfaSetup, type MfaStatus } from '../../utils/uc-api';

export function MfaPage() {
  const { t } = useI18n();
  const [status, setStatus] = useState<MfaStatus | null>(null);
  const [setup, setSetup] = useState<MfaSetup | null>(null);
  const [qrCode, setQrCode] = useState<string | null>(null);
  const [code, setCode] = useState('');
  const [busy, setBusy] = useState(false);
  const [confirmDisable, setConfirmDisable] = useState(false);

  async function load() {
    try {
      setStatus(await ucApi.mfaStatus());
    } catch (error) {
      toast.error(describeError(error, t('mfa.failed')), { id: 'mfa-status' });
    }
  }

  useEffect(() => {
    void load();
  }, []);

  useEffect(() => {
    if (!setup?.otpauthUri) {
      setQrCode(null);
      return;
    }
    void QRCode.toDataURL(setup.otpauthUri, { margin: 1, width: 220 }).then(setQrCode);
  }, [setup]);

  async function generate() {
    setBusy(true);
    try {
      setSetup(await ucApi.mfaGenerate());
      setCode('');
    } catch (error) {
      toast.error(describeError(error, t('mfa.failed')), { id: 'mfa-generate' });
    } finally {
      setBusy(false);
    }
  }

  async function bind() {
    if (!setup?.secret) {
      return;
    }
    setBusy(true);
    try {
      await ucApi.mfaBind({ secret: setup.secret, code });
      setSetup(null);
      setCode('');
      toast.success(t('mfa.bound'), { id: 'mfa-bind' });
      await load();
    } catch (error) {
      toast.error(describeError(error, t('mfa.invalid')), { id: 'mfa-bind' });
    } finally {
      setBusy(false);
    }
  }

  async function disable() {
    setConfirmDisable(false);
    setBusy(true);
    try {
      await ucApi.mfaUnbind();
      toast.success(t('mfa.unbound'), { id: 'mfa-unbind' });
      await load();
    } catch (error) {
      toast.error(describeError(error, t('mfa.failed')), { id: 'mfa-unbind' });
    } finally {
      setBusy(false);
    }
  }

  return (
    <UcShell>
      <Card>
        <CardHeader>
          <CardTitle>{t('mfa.title')}</CardTitle>
          <CardDescription>{t('mfa.description')}</CardDescription>
        </CardHeader>
        <CardContent className="space-y-6">
          {!status ? (
            <Skeleton className="h-9 w-48" />
          ) : (
            <div className="flex items-center gap-3">
              <Badge variant={status.totpEnabled ? 'default' : 'secondary'}>
                {status.totpEnabled ? t('mfa.enabled') : t('mfa.disabled')}
              </Badge>
              <span className="text-sm text-muted-foreground">
                {status.issuer} · {status.digits} digits · {status.period}s
              </span>
            </div>
          )}

          {status?.totpEnabled ? (
            <Button
              type="button"
              variant="destructive"
              disabled={busy}
              onClick={() => setConfirmDisable(true)}
            >
              {t('mfa.disable')}
            </Button>
          ) : setup ? (
            <div className="space-y-4">
              <p className="text-sm text-muted-foreground">{t('mfa.scanHint')}</p>
              {qrCode ? (
                <img
                  src={qrCode}
                  alt="otpauth"
                  className="size-56 rounded-lg border border-border bg-white p-2"
                />
              ) : null}
              <div className="rounded-md border border-border bg-muted/40 p-3 font-mono text-xs break-all">
                {setup.secret}
              </div>
              <div className="flex max-w-sm items-end gap-3">
                <Field className="flex-1">
                  <FieldLabel htmlFor="mfa-code">{t('mfa.code')}</FieldLabel>
                  <Input
                    id="mfa-code"
                    inputMode="numeric"
                    autoComplete="one-time-code"
                    value={code}
                    onChange={(event) => setCode(event.target.value)}
                  />
                </Field>
                <Button type="button" disabled={busy || code.length < 6} onClick={bind}>
                  {t('mfa.bind')}
                </Button>
              </div>
            </div>
          ) : (
            <Button type="button" disabled={busy} onClick={generate}>
              {t('mfa.generate')}
            </Button>
          )}
        </CardContent>
      </Card>

      <ConfirmDialog
        open={confirmDisable}
        title={t('mfa.disable')}
        description={t('mfa.scanHint')}
        confirmLabel={t('mfa.disable')}
        cancelLabel={t('common.cancel')}
        destructive
        onConfirm={() => void disable()}
        onOpenChange={setConfirmDisable}
      />
    </UcShell>
  );
}