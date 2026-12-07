import { useState, type FormEvent } from 'react';

import { useNavigate } from '@tanstack/react-router';

import { Button, Field, FieldError, FieldGroup, FieldLabel, Input } from '@brainid/share-ui';

import { OAuthShell } from '../../../components/oauth-shell';
import { useI18n } from '../../../i18n';
import { isCompleteUserCode, normalizeUserCode } from '../../../utils/device';
import { DeviceHeader } from './device-header';

type DeviceCodeEntryProps = {
  onBackToSignIn: () => void;
};

export function DeviceCodeEntry({ onBackToSignIn }: DeviceCodeEntryProps) {
  const { t } = useI18n();
  const navigate = useNavigate();
  const [enteredCode, setEnteredCode] = useState('');
  const [codeError, setCodeError] = useState('');

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const code = normalizeUserCode(enteredCode);
    if (!isCompleteUserCode(code)) {
      setCodeError(t('device.codeIncomplete'));
      return;
    }
    setCodeError('');
    navigate({ to: '/device', search: { user_code: code }, replace: true });
  }

  return (
    <OAuthShell>
      <div className="space-y-6">
        <DeviceHeader />
        <form noValidate onSubmit={handleSubmit}>
          <FieldGroup>
            <Field>
              <FieldLabel htmlFor="device-code">{t('device.codeLabel')}</FieldLabel>
              <Input
                id="device-code"
                name="device-code"
                autoComplete="off"
                autoFocus
                className="text-center font-mono text-base tracking-[0.3em]"
                placeholder={t('device.codePlaceholder')}
                value={enteredCode}
                onChange={(event) => {
                  setEnteredCode(normalizeUserCode(event.target.value));
                  setCodeError('');
                }}
                aria-invalid={codeError ? true : undefined}
                aria-describedby={codeError ? 'device-code-error' : undefined}
                required
              />
              {codeError ? <FieldError id="device-code-error">{codeError}</FieldError> : null}
            </Field>
            <Field>
              <Button type="submit" variant="brand" className="w-full">
                {t('device.codeContinue')}
              </Button>
            </Field>
          </FieldGroup>
        </form>
        <Button type="button" variant="ghost" className="w-full" onClick={onBackToSignIn}>
          {t('device.backToSignIn')}
        </Button>
      </div>
    </OAuthShell>
  );
}
