import { CopyIcon } from 'lucide-react';

import { Button, Field, FieldGroup, FieldLabel, Input } from '@brainid/share-ui';

import { brandInputClass } from '../../../components/form-styles';
import { useI18n } from '../../../i18n';
import type { MfaSetup } from '../../../utils/uc-api';
import { useQrCode } from '../hooks/use-qr-code';

type MfaSetupPanelProps = {
  setup: MfaSetup;
  digits: number;
  code: string;
  password: string;
  busy: boolean;
  onCodeChange: (value: string) => void;
  onPasswordChange: (value: string) => void;
  onCopySecret: () => void;
  onBind: () => void;
};

export function MfaSetupPanel({
  setup,
  digits,
  code,
  password,
  busy,
  onCodeChange,
  onPasswordChange,
  onCopySecret,
  onBind
}: MfaSetupPanelProps) {
  const { t } = useI18n();
  const qrCode = useQrCode(setup.otpauthUri);

  return (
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
        <Button type="button" variant="outline" size="sm" onClick={onCopySecret}>
          <CopyIcon className="size-4" aria-hidden />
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
            className={brandInputClass}
            value={code}
            onChange={(event) => onCodeChange(event.target.value)}
          />
          <p className="text-xs text-muted-foreground">{t('mfa.bindHint')}</p>
        </Field>
        <Field>
          <FieldLabel htmlFor="mfa-password">{t('mfa.password')}</FieldLabel>
          <Input
            id="mfa-password"
            type="password"
            autoComplete="current-password"
            className={brandInputClass}
            value={password}
            onChange={(event) => onPasswordChange(event.target.value)}
          />
        </Field>
        <Button
          type="button"
          variant="brand"
          disabled={busy || code.length < digits || password.length === 0}
          onClick={onBind}
        >
          {t('mfa.bind')}
        </Button>
      </FieldGroup>
    </div>
  );
}
