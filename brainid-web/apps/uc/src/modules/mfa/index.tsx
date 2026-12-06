import { useEffect, useState } from 'react';

import QRCode from 'qrcode';

import { CopyIcon } from 'lucide-react';

import {
  Button,
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  Field,
  FieldGroup,
  FieldLabel,
  Input,
  Skeleton,
  StatusBadge,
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
  const [password, setPassword] = useState('');
  const [busy, setBusy] = useState(false);
  const [confirmDisable, setConfirmDisable] = useState(false);
  const [loadFailed, setLoadFailed] = useState(false);
  const [loadNonce, setLoadNonce] = useState(0);

  async function load() {
    try {
      setLoadFailed(false);
      setStatus(await ucApi.mfaStatus());
    } catch (error) {
      setLoadFailed(true);
      toast.error(describeError(error, t('mfa.loadFailed')), { id: 'mfa-status' });
    }
  }

  useEffect(() => {
    void load();
  }, [loadNonce, t]);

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
      setPassword('');
    } catch (error) {
      toast.error(describeError(error, t('mfa.failed')), { id: 'mfa-generate' });
    } finally {
      setBusy(false);
    }
  }

  async function bind() {
    if (!setup?.secret || !password) {
      return;
    }
    setBusy(true);
    try {
      await ucApi.mfaBind({ secret: setup.secret, code, password });
      setSetup(null);
      setCode('');
      setPassword('');
      toast.success(t('mfa.bound'), { id: 'mfa-bind' });
      await load();
    } catch (error) {
      toast.error(describeError(error, t('mfa.invalid')), { id: 'mfa-bind' });
    } finally {
      setBusy(false);
    }
  }

  async function disable() {
    if (!password) {
      return;
    }
    setConfirmDisable(false);
    setBusy(true);
    try {
      await ucApi.mfaUnbind(password);
      setPassword('');
      toast.success(t('mfa.unbound'), { id: 'mfa-unbind' });
      await load();
    } catch (error) {
      toast.error(describeError(error, t('mfa.failed')), { id: 'mfa-unbind' });
    } finally {
      setBusy(false);
    }
  }

  async function copySecret() {
    if (!setup?.secret) {
      return;
    }
    try {
      await navigator.clipboard.writeText(setup.secret);
      toast.success(t('mfa.secretCopied'), { id: 'mfa-copy' });
    } catch {
      toast.error(t('mfa.copyFailed'), { id: 'mfa-copy' });
    }
  }

  const digits = status?.digits ?? 6;

  return (
    <UcShell>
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
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={() => setLoadNonce((value) => value + 1)}
              >
                {t('common.retry')}
              </Button>
            </div>
          ) : !status ? (
            <Skeleton className="h-9 w-48" />
          ) : (
            <>
              <div className="flex flex-wrap items-center gap-3">
                <StatusBadge tone={status.totpEnabled ? 'success' : 'neutral'}>
                  {status.totpEnabled ? t('mfa.enabled') : t('mfa.disabled')}
                </StatusBadge>
                <span className="text-sm text-muted-foreground">
                  {t('mfa.statusLine', {
                    issuer: status.issuer,
                    digits: status.digits,
                    period: status.period
                  })}
                </span>
              </div>

              {status.totpEnabled ? (
                <FieldGroup className="max-w-sm">
                  <Field>
                    <FieldLabel htmlFor="mfa-reauth-password">{t('mfa.password')}</FieldLabel>
                    <Input
                      id="mfa-reauth-password"
                      type="password"
                      autoComplete="current-password"
                      value={password}
                      onChange={(event) => setPassword(event.target.value)}
                    />
                  </Field>
                  <Button
                    type="button"
                    variant="destructive"
                    disabled={busy || password.length === 0}
                    onClick={() => setConfirmDisable(true)}
                  >
                    {t('mfa.disable')}
                  </Button>
                </FieldGroup>
              ) : setup ? (
                <div className="space-y-4">
                  <p className="text-sm text-muted-foreground">{t('mfa.scanHint')}</p>
                  {qrCode ? (
                    <img
                      src={qrCode}
                      alt={t('mfa.qrAlt')}
                      className="size-56 rounded-lg border border-border bg-card p-2"
                    />
                  ) : null}
                  <div className="flex flex-wrap items-center gap-2">
                    <code className="rounded-md border border-border bg-muted/40 px-3 py-2 font-mono text-xs break-all">
                      {setup.secret}
                    </code>
                    <Button
                      type="button"
                      variant="outline"
                      size="sm"
                      onClick={() => void copySecret()}
                    >
                      <CopyIcon className="size-4" />
                      {t('mfa.copySecret')}
                    </Button>
                  </div>
                  <FieldGroup className="max-w-sm">
                    <Field>
                      <FieldLabel htmlFor="mfa-code">{t('mfa.code')}</FieldLabel>
                      <Input
                        id="mfa-code"
                        inputMode="numeric"
                        autoComplete="one-time-code"
                        maxLength={digits}
                        value={code}
                        onChange={(event) => setCode(event.target.value)}
                      />
                      <p className="text-xs text-muted-foreground">{t('mfa.bindHint')}</p>
                    </Field>
                    <Field>
                      <FieldLabel htmlFor="mfa-password">{t('mfa.password')}</FieldLabel>
                      <Input
                        id="mfa-password"
                        type="password"
                        autoComplete="current-password"
                        value={password}
                        onChange={(event) => setPassword(event.target.value)}
                      />
                    </Field>
                    <Button
                      type="button"
                      variant="brand"
                      disabled={busy || code.length < digits || password.length === 0}
                      onClick={bind}
                    >
                      {t('mfa.bind')}
                    </Button>
                  </FieldGroup>
                </div>
              ) : (
                <Button type="button" variant="brand" disabled={busy} onClick={generate}>
                  {t('mfa.generate')}
                </Button>
              )}
            </>
          )}
        </CardContent>
      </Card>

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