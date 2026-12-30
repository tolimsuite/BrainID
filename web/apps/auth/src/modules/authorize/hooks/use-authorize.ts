import { useTranslation } from '@brainid/site-i18n/react';
import { message } from 'antd';
import { useCallback, useEffect, useMemo, useRef, useState } from 'react';

import type { AuthorizeInfo } from '../model';
import {
  buildAuthorizeLoginRedirect,
  readAuthorizeFailure,
  resolveAuthorizeToken,
  submitProtocolForm
} from '../model';
import {
  approveAuthorize,
  denyAuthorize,
  fetchAuthorizeInfo,
  switchAuthorizeAccount
} from '../requests';

export type AuthorizePhase = 'loading' | 'ready' | 'denied' | 'missing' | 'error';
export type AuthorizeAction = 'approve' | 'deny' | 'switch';

export interface AuthorizeFlow {
  phase: AuthorizePhase;
  info: AuthorizeInfo | null;
  errorMessage: string;
  submitting: boolean;
  pendingAction: AuthorizeAction | null;
  approve: () => Promise<void>;
  deny: () => Promise<void>;
  switchAccount: () => Promise<void>;
  retry: () => Promise<void>;
  returnToLogin: () => void;
}

export function useAuthorize(): AuthorizeFlow {
  const t = useTranslation();
  const token = useMemo(
    () =>
      resolveAuthorizeToken(typeof window === 'undefined' ? '' : window.location.search),
    []
  );
  const [phase, setPhase] = useState<AuthorizePhase>(() => (token ? 'loading' : 'missing'));
  const [info, setInfo] = useState<AuthorizeInfo | null>(null);
  const [errorMessage, setErrorMessage] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [pendingAction, setPendingAction] = useState<AuthorizeAction | null>(null);
  const requestIdRef = useRef(0);

  const redirectToLogin = useCallback(
    (targetToken: string): void => {
      window.location.replace(buildAuthorizeLoginRedirect(targetToken));
    },
    []
  );

  const loadInfo = useCallback(async (): Promise<void> => {
    if (!token) {
      setPhase('missing');
      return;
    }
    const requestId = ++requestIdRef.current;
    setPhase('loading');
    setErrorMessage('');
    try {
      const envelope = await fetchAuthorizeInfo(token);
      if (requestId !== requestIdRef.current) {
        return;
      }
      if (envelope.success && envelope.result) {
        setInfo(envelope.result);
        setPhase('ready');
        return;
      }
      setErrorMessage(envelope.message || t('pages.authorize.error.invalid'));
      setPhase('error');
    } catch (reason) {
      if (requestId !== requestIdRef.current) {
        return;
      }
      const failure = readAuthorizeFailure(reason);
      if (failure.status === 401) {
        redirectToLogin(token);
        return;
      }
      setErrorMessage(
        failure.message ||
          (failure.status !== undefined
            ? t('pages.authorize.error.invalid')
            : t('pages.authorize.error.network'))
      );
      setPhase('error');
    }
  }, [redirectToLogin, t, token]);

  useEffect(() => {
    void loadInfo();
    return () => {
      requestIdRef.current += 1;
    };
  }, [loadInfo]);

  const approve = useCallback(async (): Promise<void> => {
    if (!token || submitting) {
      return;
    }
    setSubmitting(true);
    setPendingAction('approve');
    try {
      const envelope = await approveAuthorize(token);
      if (envelope.success && envelope.result) {
        const { redirectUrl, form } = envelope.result;
        if (redirectUrl) {
          window.location.replace(redirectUrl);
          return;
        }
        if (form) {
          submitProtocolForm(form);
          return;
        }
        message.error(t('pages.authorize.error.redirect_missing'));
        return;
      }
      if (!envelope.success) {
        message.error(envelope.message || t('pages.authorize.error.approve_failed'));
        return;
      }
      message.error(t('pages.authorize.error.redirect_missing'));
    } catch (reason) {
      const failure = readAuthorizeFailure(reason);
      if (failure.status === 401) {
        redirectToLogin(token);
        return;
      }
      message.error(failure.message || t('pages.authorize.error.approve_failed'));
    } finally {
      setSubmitting(false);
      setPendingAction(null);
    }
  }, [redirectToLogin, submitting, t, token]);

  const deny = useCallback(async (): Promise<void> => {
    if (!token || submitting) {
      return;
    }
    setSubmitting(true);
    setPendingAction('deny');
    try {
      const envelope = await denyAuthorize(token);
      if (envelope.success && envelope.result) {
        if (envelope.result.errorRedirectUrl) {
          window.location.replace(envelope.result.errorRedirectUrl);
          return;
        }
        setPhase('denied');
        return;
      }
      if (!envelope.success) {
        message.error(envelope.message || t('pages.authorize.error.deny_failed'));
        return;
      }
      setPhase('denied');
    } catch (reason) {
      const failure = readAuthorizeFailure(reason);
      if (failure.status === 401) {
        redirectToLogin(token);
        return;
      }
      message.error(failure.message || t('pages.authorize.error.deny_failed'));
    } finally {
      setSubmitting(false);
      setPendingAction(null);
    }
  }, [redirectToLogin, submitting, t, token]);

  const switchAccount = useCallback(async (): Promise<void> => {
    if (!token || submitting) {
      return;
    }
    setSubmitting(true);
    setPendingAction('switch');
    try {
      const envelope = await switchAuthorizeAccount(token);
      if (envelope.success && envelope.result) {
        window.location.replace(envelope.result.loginUrl || '/login');
        return;
      }
      message.error(envelope.message || t('pages.authorize.error.switch_failed'));
    } catch (reason) {
      const failure = readAuthorizeFailure(reason);
      if (failure.status === 401) {
        redirectToLogin(token);
        return;
      }
      message.error(failure.message || t('pages.authorize.error.switch_failed'));
    } finally {
      setSubmitting(false);
      setPendingAction(null);
    }
  }, [redirectToLogin, submitting, t, token]);

  const returnToLogin = useCallback((): void => {
    window.location.replace('/login');
  }, []);

  return {
    phase,
    info,
    errorMessage,
    submitting,
    pendingAction,
    approve,
    deny,
    switchAccount,
    retry: loadInfo,
    returnToLogin
  };
}
