import { useEffect, useMemo, useRef, useState, type FormEvent } from 'react';

import type { BrainIdLoginOptions, BrainIdSession } from '@brainid/authentication';
import { toast } from '@brainid/share-ui';

import { i18n } from '../../../i18n';
import { authClient } from '../../../utils/client';
import { errorCode, localizeError } from '../../../utils/errors';
import { trackLoginEvent } from '../../../utils/metrics';
import {
  TAB_ORDER,
  captchaEnabled,
  identifierError,
  isLoginTab,
  type LoginFieldError,
  type LoginTab
} from '../model';

type UseLoginFormOptions = {
  options: BrainIdLoginOptions | null;
  captchaState: string;
  initialUsername: string;
  redirectBlocked: boolean;
  onUntrustedRedirect: () => void;
  onRefreshCaptcha: () => void;
  onLogin: (session: BrainIdSession, rememberMe: boolean) => void;
};

export function useLoginForm({
  options,
  captchaState,
  initialUsername,
  redirectBlocked,
  onUntrustedRedirect,
  onRefreshCaptcha,
  onLogin
}: UseLoginFormOptions) {
  const [tab, setTab] = useState<LoginTab>('account');
  const previousTab = useRef<LoginTab>('account');
  const [username, setUsername] = useState(initialUsername);
  const [password, setPassword] = useState('');
  const [otpCode, setOtpCode] = useState('');
  const [sendingCode, setSendingCode] = useState(false);
  const [captcha, setCaptcha] = useState('');
  const [rememberMe, setRememberMe] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [formError, setFormError] = useState('');
  const [codeCooldown, setCodeCooldown] = useState(0);
  const [fieldError, setFieldError] = useState<LoginFieldError | null>(null);
  const identifierRef = useRef<HTMLInputElement>(null);
  const passwordRef = useRef<HTMLInputElement>(null);
  const otpRef = useRef<HTMLInputElement>(null);

  const phoneEnabled = options?.phoneLoginEnabled === true;
  const availableTabs = useMemo(
    () => TAB_ORDER.filter((mode) => mode !== 'phone' || phoneEnabled),
    [phoneEnabled]
  );

  useEffect(() => {
    if (options && !availableTabs.includes(tab)) {
      previousTab.current = tab;
      setTab(availableTabs[0] ?? 'account');
    }
  }, [availableTabs, options, tab]);

  useEffect(() => {
    if (codeCooldown <= 0) {
      return;
    }
    const timer = window.setTimeout(() => setCodeCooldown((value) => value - 1), 1000);
    return () => window.clearTimeout(timer);
  }, [codeCooldown]);

  function handleTabChange(value: string | null) {
    if (!value || !isLoginTab(value) || (value === 'phone' && !phoneEnabled)) {
      return;
    }
    previousTab.current = tab;
    setTab(value);
    setPassword('');
    setOtpCode('');
    setCaptcha('');
    setFieldError(null);
    setFormError('');
  }

  function validateIdentifier() {
    return identifierError(tab, username, (key) => i18n.t(key));
  }

  async function sendMobileCode() {
    if (!options || !phoneEnabled || sendingCode || codeCooldown > 0) {
      return;
    }
    const message = validateIdentifier();
    if (message) {
      setFieldError({ field: 'identifier', message });
      identifierRef.current?.focus();
      toast.error(message, { id: 'login-input' });
      return;
    }
    setSendingCode(true);
    setFieldError(null);
    try {
      await authClient.sendMobileCode(username.trim(), options.state ?? '');
      setCodeCooldown(60);
      toast.success(i18n.t('login.codeSent'), { id: 'login-code' });
    } catch (codeError) {
      toast.error(
        localizeError(codeError, i18n.t('login.codeFailed'), (key) => i18n.t(key)),
        {
          id: 'login-code'
        }
      );
    } finally {
      setSendingCode(false);
    }
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submitting) {
      return;
    }
    if (redirectBlocked) {
      onUntrustedRedirect();
      return;
    }
    if (!options) {
      toast.error(i18n.t('login.loadFailed'), { id: 'login-submit' });
      return;
    }
    if (tab === 'phone' && !phoneEnabled) {
      setTab('account');
      return;
    }
    const message = validateIdentifier();
    if (message) {
      setFieldError({ field: 'identifier', message });
      identifierRef.current?.focus();
      toast.error(message, { id: 'login-input' });
      return;
    }
    if (tab === 'phone' && !otpCode.trim()) {
      const otpMessage = i18n.t('login.codeRequired');
      setFieldError({ field: 'otp', message: otpMessage });
      otpRef.current?.focus();
      toast.error(otpMessage, { id: 'login-input' });
      return;
    }
    if (tab !== 'phone' && !password) {
      const passwordMessage = i18n.t('login.passwordRequired');
      setFieldError({ field: 'password', message: passwordMessage });
      passwordRef.current?.focus();
      toast.error(passwordMessage, { id: 'login-input' });
      return;
    }
    setFieldError(null);
    setFormError('');

    trackLoginEvent('login_attempted', { mode: tab });
    setSubmitting(true);

    try {
      const session =
        tab === 'phone'
          ? await authClient.signIn({
              authType: 'mobile',
              mobile: username.trim(),
              otpCaptcha: otpCode.trim(),
              state: options.state,
              remeberMe: rememberMe ? 'true' : undefined
            })
          : await authClient.signIn({
              authType: 'normal',
              username: username.trim(),
              password,
              state: captchaState || options.state,
              captcha: captchaEnabled(options) ? captcha.trim() : undefined,
              remeberMe: rememberMe ? 'true' : undefined
            });

      trackLoginEvent('login_succeeded', {
        mode: tab,
        twoFactor: (session.twoFactor ?? 0) > 0
      });
      onLogin(session, rememberMe);
    } catch (signInError) {
      trackLoginEvent('login_failed', { mode: tab, code: errorCode(signInError) ?? 0 });
      const errorMessage = localizeError(signInError, i18n.t('login.failed'), (key) => i18n.t(key));
      setFormError(errorMessage);
      toast.error(errorMessage, { id: 'login-submit', duration: 8000 });
      if (tab !== 'phone') {
        setCaptcha('');
        onRefreshCaptcha();
      }
    } finally {
      setSubmitting(false);
    }
  }

  return {
    tab,
    previousTab,
    availableTabs,
    handleTabChange,
    username,
    password,
    otpCode,
    captcha,
    rememberMe,
    sendingCode,
    submitting,
    formError,
    fieldError,
    codeCooldown,
    identifierRef,
    passwordRef,
    otpRef,
    setUsername,
    setPassword,
    setOtpCode,
    setCaptcha,
    setRememberMe,
    setFormError,
    setFieldError,
    sendMobileCode,
    handleSubmit
  };
}

export type LoginFormController = ReturnType<typeof useLoginForm>;
