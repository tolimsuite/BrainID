import { useState, type FormEvent } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import { describeError } from '../../../utils/errors';
import { ucApi, type IssuedUcToken } from '../../../utils/uc-api';
import { parseExpiresInDays, parseTokenScopes } from '../../../utils/validation';
import { emptyTokenForm, type TokenFormValues } from '../model';

export function useTokenForm() {
  const { t } = useI18n();
  const [form, setForm] = useState<TokenFormValues>(emptyTokenForm);
  const [busy, setBusy] = useState(false);

  function change(field: keyof TokenFormValues, value: string) {
    setForm((current) => ({ ...current, [field]: value }));
  }

  function reset() {
    setForm(emptyTokenForm);
  }

  async function submit(event: FormEvent<HTMLFormElement>): Promise<IssuedUcToken | null> {
    event.preventDefault();
    if (busy) {
      return null;
    }
    const name = form.name.trim();
    if (!name) {
      toast.error(t('tokens.nameRequired'), { id: 'tokens-create' });
      return null;
    }
    const scopes = parseTokenScopes(form.scopes);
    if (!scopes.ok) {
      toast.error(
        t(scopes.error === 'tooManyScopes' ? 'tokens.scopesTooMany' : 'tokens.scopesInvalid'),
        { id: 'tokens-create' }
      );
      return null;
    }
    const expires = parseExpiresInDays(form.expiresInDays);
    if (!expires.ok) {
      toast.error(t('tokens.expiresInvalid'), { id: 'tokens-create' });
      return null;
    }
    setBusy(true);
    try {
      const token = await ucApi.createToken({
        name,
        scopes: scopes.value,
        expiresInDays: expires.value
      });
      toast.success(t('tokens.created'), { id: 'tokens-create' });
      return token;
    } catch (error) {
      const message = describeError(error, t('tokens.failed'));
      toast.error(message, { id: 'tokens-create' });
      return null;
    } finally {
      setBusy(false);
    }
  }

  return { form, busy, change, reset, submit };
}
