import { useState, type FormEvent } from 'react';

import { Button, Field, FieldGroup, toast } from '@brainid/share-ui';

import { i18n, useI18n } from '../../../../i18n';
import { FormAlert } from '../../../../components/form-alert';
import { localizeError } from '../../../../utils/errors';
import { trackLoginEvent } from '../../../../utils/metrics';
import { requestMagicLink } from '../../../../utils/passwordless';
import { AccountField, PanelHeader, useCooldown } from './shared';

export function MagicLinkPanel({ onBack }: { onBack: () => void }) {
  const { t } = useI18n();
  const [account, setAccount] = useState('');
  const [sending, setSending] = useState(false);
  const [sent, setSent] = useState(false);
  const [error, setError] = useState('');
  const [cooldown, setCooldown] = useCooldown();

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (sending || cooldown > 0) {
      return;
    }
    const value = account.trim();
    if (!value) {
      const message = i18n.t('login.accountRequired');
      setError(message);
      toast.error(message, { id: 'login-magic' });
      return;
    }
    setSending(true);
    setError('');
    try {
      await requestMagicLink(value);
      trackLoginEvent('passwordless_magic_sent');
      setSent(true);
      setCooldown(60);
      toast.success(i18n.t('login.magicSent'), { id: 'login-magic' });
    } catch (requestError) {
      trackLoginEvent('passwordless_magic_failed');
      const message = localizeError(requestError, i18n.t('login.magicFailed'), (key) =>
        i18n.t(key)
      );
      setError(message);
      toast.error(message, { id: 'login-magic' });
    } finally {
      setSending(false);
    }
  }

  return (
    <div className="mt-6 space-y-4">
      <PanelHeader title={t('login.magicTitle')} hint={t('login.magicHint')} onBack={onBack} />
      <form noValidate onSubmit={handleSubmit}>
        {error ? <FormAlert message={error} className="mb-4" /> : null}
        <FieldGroup>
          <AccountField
            id="magic-account"
            value={account}
            onChange={(value) => {
              setAccount(value);
              setError('');
            }}
          />
          {sent ? (
            <p className="rounded-lg bg-muted px-3 py-2 text-sm text-muted-foreground">
              {t('login.magicSent')}
            </p>
          ) : null}
          <Field>
            <Button
              type="submit"
              variant="brand"
              className="w-full"
              disabled={sending || cooldown > 0}
            >
              {sending
                ? t('login.magicSubmitting')
                : cooldown > 0
                  ? t('login.resendIn', { seconds: cooldown })
                  : t('login.magicSubmit')}
            </Button>
          </Field>
        </FieldGroup>
      </form>
    </div>
  );
}
