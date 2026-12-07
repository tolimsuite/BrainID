import { useEffect, useState } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import { describeError } from '../../../utils/errors';
import { ucApi, type ContactChallenge, type UcProfile } from '../../../utils/uc-api';
import {
  contactFailureKey,
  DEFAULT_RESEND_SECONDS,
  normalizeContactValue,
  validateContactCode,
  validateContactPassword,
  validateContactValue,
  type ContactKind
} from '../model';

type ContactStep = 'request' | 'confirm';

type ContactApi = {
  send: (value: string, password: string) => Promise<ContactChallenge>;
  confirm: (value: string, code: string, password: string) => Promise<UcProfile>;
};

const CONTACT_API: Record<ContactKind, ContactApi> = {
  email: { send: ucApi.sendEmailChange, confirm: ucApi.confirmEmailChange },
  mobile: { send: ucApi.sendMobileChange, confirm: ucApi.confirmMobileChange }
};

export function useContactChange(kind: ContactKind) {
  const { t } = useI18n();
  const [step, setStep] = useState<ContactStep>('request');
  const [value, setValue] = useState('');
  const [password, setPassword] = useState('');
  const [code, setCode] = useState('');
  const [destination, setDestination] = useState('');
  const [sending, setSending] = useState(false);
  const [confirming, setConfirming] = useState(false);
  const [countdown, setCountdown] = useState(0);

  useEffect(() => {
    if (countdown <= 0) {
      return;
    }
    const timer = setTimeout(() => setCountdown((current) => current - 1), 1000);
    return () => clearTimeout(timer);
  }, [countdown]);

  function reset() {
    setStep('request');
    setValue('');
    setPassword('');
    setCode('');
    setDestination('');
    setCountdown(0);
  }

  async function requestCode(): Promise<boolean> {
    if (sending || countdown > 0) {
      return false;
    }
    const toastId = `profile-contact-${kind}`;
    const failure = validateContactValue(kind, value) ?? validateContactPassword(password);
    if (failure) {
      toast.error(t(contactFailureKey(kind, failure)), { id: toastId });
      return false;
    }
    const normalized = normalizeContactValue(kind, value);
    setSending(true);
    try {
      const challenge = await CONTACT_API[kind].send(normalized, password);
      const target = challenge.destination ?? normalized;
      setDestination(target);
      setCountdown(challenge.resendIntervalSeconds ?? DEFAULT_RESEND_SECONDS);
      setStep('confirm');
      toast.success(t('profile.codeSent', { destination: target }), {
        id: toastId
      });
      return true;
    } catch (error) {
      toast.error(describeError(error, t('profile.contactChangeFailed')), {
        id: toastId,
        duration: 8000
      });
      return false;
    } finally {
      setSending(false);
    }
  }

  async function confirmChange(): Promise<UcProfile | null> {
    if (confirming) {
      return null;
    }
    const toastId = `profile-contact-${kind}`;
    const failure = validateContactCode(code);
    if (failure) {
      toast.error(t(contactFailureKey(kind, failure)), { id: toastId });
      return null;
    }
    setConfirming(true);
    try {
      const updated = await CONTACT_API[kind].confirm(
        normalizeContactValue(kind, value),
        code.trim(),
        password
      );
      toast.success(t('profile.contactChanged'), { id: toastId });
      return updated;
    } catch (error) {
      toast.error(describeError(error, t('profile.contactChangeFailed')), {
        id: toastId,
        duration: 8000
      });
      return null;
    } finally {
      setConfirming(false);
    }
  }

  return {
    step,
    value,
    password,
    code,
    destination,
    sending,
    confirming,
    countdown,
    setValue,
    setPassword,
    setCode,
    requestCode,
    confirmChange,
    reset
  };
}
