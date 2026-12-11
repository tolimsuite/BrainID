import type { IdentityProviderResult } from '@brainid/api-client';
import { useTranslation } from '@brainid/site-i18n/react';
import type { AuthResultEnvelope } from '@brainid/site-authentication';
import { message } from 'antd';
import { useEffect, useState } from 'react';

import { RESULT_STATE, SESSION_STATUS } from '../../../constant';
import { useLoginRedirect, useRedirectUri } from '../../../hooks';
import { fetchSessionStatus } from '../../../requests';
import { emailValidator, openPopup, resolveLoginTarget } from '../../../utils';
import { RESET_PASSWORD_PATH } from '../../../utils/redirect';
import type { LoginFormValues, LoginType } from '../model';
import {
  authService,
  fetchLoginConfig,
  otpLogin,
  redirectTo,
  redirectToJump
} from '../requests';

function readErrorMessage(reason: unknown): string | undefined {
  if (typeof reason !== 'object' || reason === null || !('response' in reason)) {
    return undefined;
  }
  const data = (reason as { response?: { data?: { message?: unknown } } }).response?.data;
  return typeof data?.message === 'string' && data.message ? data.message : undefined;
}

export interface UseLoginOptions {
  onCodeRejected: () => void;
}

export interface LoginFlow {
  ready: boolean;
  redirectUri: string | undefined;
  idps: IdentityProviderResult[];
  submitting: boolean;
  bindMode: boolean;
  cancelBind: () => void;
  submit: (loginType: LoginType, values: LoginFormValues) => Promise<void>;
  openIdp: (idp: IdentityProviderResult) => void;
}

export function useLogin({ onCodeRejected }: UseLoginOptions): LoginFlow {
  const t = useTranslation();
  const redirectUri = useRedirectUri();
  const loginRedirect = useLoginRedirect();
  const loginTarget = resolveLoginTarget(redirectUri, loginRedirect);
  const [ready, setReady] = useState(false);
  const [bindMode, setBindMode] = useState(false);
  const [idps, setIdps] = useState<IdentityProviderResult[]>([]);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    let active = true;
    void fetchSessionStatus()
      .then((status) => {
        if (!active) {
          return;
        }
        if (status?.authenticated) {
          redirectTo(loginTarget);
          return;
        }
        setReady(true);
      })
      .catch(() => {
        if (active) {
          setReady(true);
        }
      });
    void fetchLoginConfig()
      .then((list) => {
        if (active) {
          setIdps(list);
        }
      })
      // The config only adds IdP shortcuts; password login must work without it.
      .catch(() => undefined);
    return () => {
      active = false;
    };
  }, [loginTarget]);

  const submit = async (loginType: LoginType, values: LoginFormValues): Promise<void> => {
    setSubmitting(true);
    try {
      let result: AuthResultEnvelope;
      if (loginType === 'otp') {
        const recipient = values.recipient ?? '';
        result = await otpLogin(emailValidator(recipient), {
          recipient,
          code: values.code ?? '',
          rememberMe: values['remember-me'],
          redirectUri: loginTarget
        });
      } else {
        const credentials = {
          username: values.username ?? '',
          password: values.password ?? '',
          rememberMe: values['remember-me'],
          redirectUri: loginTarget
        };
        result = await authService.login(credentials);
        if (!result.success && result.status === RESULT_STATE.EX900005) {
          // Signature verification fails once the cached secret goes stale; retry with a fresh one.
          result = await authService.login(credentials);
        }
      }
      if (result.success) {
        const status = await fetchSessionStatus().catch(() => undefined);
        if (status?.status === SESSION_STATUS.REQUIRE_RESET_PASSWORD) {
          redirectTo(RESET_PASSWORD_PATH);
          return;
        }
        redirectToJump();
        return;
      }
      if (result.status === SESSION_STATUS.REQUIRE_USER_BIND) {
        setBindMode(true);
        return;
      }
      if (result.status === RESULT_STATE.EX000102) {
        onCodeRejected();
        return;
      }
      message.error(result.message ?? t('pages.login.error-message'));
    } catch (reason) {
      // Transport failures (502/network) carry no envelope; show a friendly copy instead.
      message.error(readErrorMessage(reason) ?? t('pages.login.network-error'));
    } finally {
      setSubmitting(false);
    }
  };

  const openIdp = (idp: IdentityProviderResult): void => {
    if (!idp.authorizationUri) {
      return;
    }
    const path = redirectUri
      ? `${idp.authorizationUri}?redirect_uri=${encodeURIComponent(redirectUri)}`
      : idp.authorizationUri;
    openPopup(path, (event, popup) => {
      if (event.source !== popup || typeof event.data !== 'string') {
        return;
      }
      let payload: { success?: boolean; message?: string };
      try {
        payload = JSON.parse(event.data) as { success?: boolean; message?: string };
      } catch {
        return;
      }
      if (payload.success) {
        redirectTo(loginTarget);
        return;
      }
      if (payload.message) {
        message.error(payload.message);
      }
    });
  };

  return {
    ready,
    redirectUri,
    idps,
    submitting,
    bindMode,
    cancelBind: () => setBindMode(false),
    submit,
    openIdp
  };
}
