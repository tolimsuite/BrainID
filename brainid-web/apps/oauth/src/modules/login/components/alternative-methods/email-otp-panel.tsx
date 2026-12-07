import { useState, type FormEvent } from 'react';

import type { BrainIdSession } from '@brainid/authentication';
import {
  Button,
  Field,
  FieldDescription,
  FieldGroup,
  FieldLabel,
  Input,
  toast
} from '@brainid/share-ui';

import { i18n, useI18n } from '../../../../i18n';
import { localizeError } from '../../../../utils/errors';
import { requestEmailOtp, verifyEmailOtp } from '../../../../utils/passwordless';
import { AccountField, FormError, PanelHeader, useCooldown } from './shared';

const EMAIL_OTP_PATTERN = /^\d{6}$/;

type EmailOtpPanelProps = {
  onBack: () => void;
  onLogin: (session: BrainIdSession) => void;
};

export function EmailOtpPanel({ onBack, onLogin }: EmailOtpPanelProps) {
  const { t } = useI18n();
  const [account, setAccount] = useState('');
  const [code, setCode] = useState('');
  const [sending, setSending] = useState(false);
  const [verifying, setVerifying] = useState(false);
  const [codeSent, setCodeSent] = useState(false);
  const [error, setError] = useState('');
  const [cooldown, setCooldown] = useCooldown();

  async function sendCode() {
    if (sending || cooldown > 0) {
      return;
    }
    const value = account.trim();
    if (!value) {
      const message = i18n.t('login.accountRequired');
      setError(message);
      toast.error(message, { id: 'login-email-otp' });
      return;
    }
    setSending(true);
    setError('');
    try {
      await requestEmailOtp(value);
      setCodeSent(true);
      setCooldown(60);
      toast.success(i18n.t('login.emailOtpSent'), { id: 'login-email-otp' });
    } catch (requestError) {
      const message = localizeError(requestError, i18n.t('login.emailOtpFailed'), (key) =>
        i18n.t(key)
      );
      setError(message);
      toast.error(message, { id: 'login-email-otp' });
    } finally {
      setSending(false);
    }
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (verifying) {
      return;
    }
    const value = account.trim();
    if (!value) {
      const message = i18n.t('login.accountRequired');
      setError(message);
      toast.error(message, { id: 'login-email-otp' });
      return;
    }
    const trimmedCode = code.trim();
    if (!EMAIL_OTP_PATTERN.test(trimmedCode)) {
      const message = i18n.t(trimmedCode ? 'login.codeFormat' : 'login.codeRequired');
      setError(message);
      toast.error(message, { id: 'login-email-otp' });
      return;
    }
    setVerifying(true);
    setError('');
    try {
      const session = await verifyEmailOtp(value, trimmedCode);
      onLogin(session);
    } catch (verifyError) {
      const message = localizeError(verifyError, i18n.t('login.emailOtpFailed'), (key) =>
        i18n.t(key)
      );
      setError(message);
      toast.error(message, { id: 'login-email-otp', duration: 8000 });
    } finally {
      setVerifying(false);
    }
  }

  return (
    <div className="mt-6 space-y-4">
      <PanelHeader
        title={t('login.emailOtpTitle')}
        hint={t('login.emailOtpHint')}
        onBack={onBack}
      />
      <form noValidate onSubmit={handleSubmit}>
        {error ? <FormError message={error} /> : null}
        <FieldGroup>
          <AccountField
            id="email-otp-account"
            value={account}
            onChange={(value) => {
              setAccount(value);
              setError('');
            }}
          />
          <Field>
            <FieldLabel htmlFor="email-otp-code">{t('login.code')}</FieldLabel>
            <div className="flex items-center gap-2">
              <Input
                id="email-otp-code"
                name="code"
                inputMode="numeric"
                autoComplete="one-time-code"
                className="focus-visible:border-brand focus-visible:ring-brand/30"
                value={code}
                onChange={(event) => {
                  setCode(event.target.value);
                  setError('');
                }}
                maxLength={6}
                required
              />
              <Button
                type="button"
                variant="outline"
                className="shrink-0"
                disabled={sending || cooldown > 0}
                onClick={() => void sendCode()}
              >
                {sending
                  ? t('common.loading')
                  : cooldown > 0
                    ? t('login.resendIn', { seconds: cooldown })
                    : t('login.getCode')}
              </Button>
            </div>
            {codeSent ? <FieldDescription>{t('login.emailOtpSent')}</FieldDescription> : null}
          </Field>
          <Field>
            <Button type="submit" variant="brand" className="w-full" disabled={verifying}>
              {verifying ? t('login.emailOtpVerifying') : t('login.emailOtpSubmit')}
            </Button>
          </Field>
        </FieldGroup>
      </form>
    </div>
  );
}
