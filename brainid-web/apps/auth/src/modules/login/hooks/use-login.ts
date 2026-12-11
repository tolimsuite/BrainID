import type { AuthIdentityProviderResult } from '@brainid/api-client';
import { useTranslation } from '@brainid/site-i18n/react';
import type { AuthResultEnvelope } from '@brainid/site-authentication';
import { message } from 'antd';
import { useEffect, useState } from 'react';

import { RESET_PASSWORD_PATH, RESULT_STATE, SESSION_STATUS } from '../../../constant';
import { fetchSessionStatus } from '../../../requests';
import { emailValidator, openPopup } from '../../../utils';
import type { LoginFormValues, LoginType } from '../model';
import {
  authService,
  fetchLoginConfig,
  otpLogin,
  redirectTo,
  redirectToContinue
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
  idps: AuthIdentityProviderResult[];
  submitting: boolean;
  bindMode: boolean;
  cancelBind: () => void;
  submit: (loginType: LoginType, values: LoginFormValues) => Promise<void>;
  openIdp: (idp: AuthIdentityProviderResult) => void;
}

export function useLogin({ onCodeRejected }: UseLoginOptions): LoginFlow {
  const t = useTranslation();
  const [ready, setReady] = useState(false);
  const [bindMode, setBindMode] = useState(false);
  const [idps, setIdps] = useState<AuthIdentityProviderResult[]>([]);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    let active = true;
    void fetchSessionStatus()
      .then((status) => {
        if (!active) {
          return;
        }
        if (status?.authenticated) {
          redirectToContinue();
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
  }, []);

  const submit = async (loginType: LoginType, values: LoginFormValues): Promise<void> => {
    setSubmitting(true);
    try {
      let result: AuthResultEnvelope;
      if (loginType === 'otp') {
        const recipient = values.recipient ?? '';
        result = await otpLogin(emailValidator(recipient), {
          recipient,
          code: values.code ?? '',
          rememberMe: values['remember-me']
        });
      } else {
        const credentials = {
          username: values.username ?? '',
          password: values.password ?? '',
          rememberMe: values['remember-me']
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
        redirectToContinue();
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

  const openIdp = (idp: AuthIdentityProviderResult): void => {
    if (!idp.authorizationUri) {
      return;
    }
    openPopup(idp.authorizationUri, (event, popup) => {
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
        redirectToContinue();
        return;
      }
      if (payload.message) {
        message.error(payload.message);
      }
    });
  };

  return {
    ready,
    idps,
    submitting,
    bindMode,
    cancelBind: () => setBindMode(false),
    submit,
    openIdp
  };
}
