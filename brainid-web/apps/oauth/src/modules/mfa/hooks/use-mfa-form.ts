import { useRef, useState, type FormEvent } from 'react';

import type { BrainIdSession } from '@brainid/authentication';
import { toast } from '@brainid/share-ui';

import type { PendingMfa } from '../../../context/session';
import { useI18n } from '../../../i18n';
import { authClient } from '../../../utils/client';
import { describeError } from '../../../utils/errors';

type UseMfaFormOptions = {
  pendingMfa: PendingMfa;
  onLogin: (session: BrainIdSession) => void;
};

export function useMfaForm({ pendingMfa, onLogin }: UseMfaFormOptions) {
  const { t } = useI18n();
  const [code, setCode] = useState('');
  const [fieldError, setFieldError] = useState('');
  const [formError, setFormError] = useState('');
  const codeRef = useRef<HTMLInputElement>(null);
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submitting) {
      return;
    }
    if (!code.trim()) {
      const message = t('mfa.codeRequired');
      setFieldError(message);
      codeRef.current?.focus();
      toast.error(message, { id: 'mfa-input' });
      return;
    }
    setFieldError('');
    setFormError('');

    setSubmitting(true);

    try {
      const session = await authClient.completeMfa({
        jwtToken: pendingMfa.token,
        otpCaptcha: code.trim(),
        remeberMe: pendingMfa.rememberMe ? 'true' : undefined
      });
      onLogin(session);
    } catch (verifyError) {
      const message = describeError(verifyError, t('mfa.failed'));
      setFormError(message);
      toast.error(message, { id: 'mfa-error', duration: 8000 });
    } finally {
      setSubmitting(false);
    }
  }

  return {
    code,
    fieldError,
    formError,
    submitting,
    codeRef,
    setCode,
    setFormError,
    setFieldError,
    handleSubmit
  };
}
