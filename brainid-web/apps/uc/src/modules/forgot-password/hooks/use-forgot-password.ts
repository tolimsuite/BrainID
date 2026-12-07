import { useEffect, useState, type FormEvent } from 'react';

import { useNavigate } from '@tanstack/react-router';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import { describeError } from '../../../utils/errors';
import { oauthClient } from '../../../utils/oauth-client';
import { RESEND_COUNTDOWN_SECONDS } from '../model';

export type ForgotPasswordController = {
  account: string;
  code: string;
  password: string;
  confirmPassword: string;
  sending: boolean;
  submitting: boolean;
  countdown: number;
  formError: string;
  setAccount: (value: string) => void;
  setCode: (value: string) => void;
  setPassword: (value: string) => void;
  setConfirmPassword: (value: string) => void;
  setFormError: (message: string) => void;
  sendCode: () => Promise<void>;
  submit: (event: FormEvent<HTMLFormElement>) => Promise<void>;
};

export function useForgotPassword(): ForgotPasswordController {
  const { t } = useI18n();
  const navigate = useNavigate();
  const [state, setState] = useState('');
  const [account, setAccount] = useState('');
  const [code, setCode] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [sending, setSending] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [countdown, setCountdown] = useState(0);
  const [formError, setFormError] = useState('');

  useEffect(() => {
    void oauthClient
      .loginOptions()
      .then((options) => setState(options.state ?? ''))
      .catch(() => setState(''));
  }, []);

  useEffect(() => {
    if (countdown <= 0) {
      return;
    }
    const timer = setTimeout(() => setCountdown((value) => value - 1), 1000);
    return () => clearTimeout(timer);
  }, [countdown]);

  async function sendCode() {
    if (!account.trim()) {
      toast.error(t('common.required'), { id: 'forgot-send' });
      return;
    }
    setSending(true);
    try {
      await oauthClient.sendPasswordResetCode(account.trim(), state);
      toast.success(t('forgot.sent'), { id: 'forgot-send' });
      setCountdown(RESEND_COUNTDOWN_SECONDS);
    } catch (error) {
      toast.error(describeError(error, t('forgot.failed')), { id: 'forgot-send' });
    } finally {
      setSending(false);
    }
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submitting) {
      return;
    }
    if (password !== confirmPassword) {
      setFormError(t('forgot.mismatch'));
      toast.error(t('forgot.mismatch'), { id: 'forgot-submit' });
      return;
    }
    setFormError('');
    setSubmitting(true);
    try {
      await oauthClient.resetPassword({
        account: account.trim(),
        code: code.trim(),
        password,
        confirmPassword,
        state
      });
      toast.success(t('forgot.success'), { id: 'forgot-submit', duration: 6000 });
      await navigate({ to: '/login', search: true, replace: true });
    } catch (error) {
      const message = describeError(error, t('forgot.failed'));
      setFormError(message);
      toast.error(message, { id: 'forgot-submit', duration: 8000 });
    } finally {
      setSubmitting(false);
    }
  }

  return {
    account,
    code,
    password,
    confirmPassword,
    sending,
    submitting,
    countdown,
    formError,
    setAccount,
    setCode,
    setPassword,
    setConfirmPassword,
    setFormError,
    sendCode,
    submit
  };
}
