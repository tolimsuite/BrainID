import type { AuthIdentityProviderResult } from '@brainid/api-client';
import { useTranslation } from '@brainid/site-i18n/react';
import type { AuthResultEnvelope } from '@brainid/site-authentication';
import {
  isTrustedPopupMessage,
  postPopupMessage,
  resolvePopupOrigin
} from '@brainid/site-utils';
import { message } from 'antd';
import { useEffect, useState } from 'react';

import { RESULT_STATE, SESSION_STATUS } from '../../../constant';
import { fetchSessionStatus } from '../../../requests';
import { emailValidator, openPopup } from '../../../utils';
import { buildResetPasswordRedirect } from '../model';
import type { LoginFormValues, LoginType } from '../model';
import type { MfaChallenge } from '../requests';
import {
  authService,
  fetchLoginConfig,
  fetchMfaChallenge,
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
  mfaChallenge: MfaChallenge | null;
  cancelBind: () => void;
  submit: (loginType: LoginType, values: LoginFormValues) => Promise<void>;
  completeMfa: () => Promise<void>;
  refreshMfaChallenge: () => Promise<boolean>;
  openIdp: (idp: AuthIdentityProviderResult) => void;
}

export function useLogin({ onCodeRejected }: UseLoginOptions): LoginFlow {
  const t = useTranslation();
  const [ready, setReady] = useState(false);
  const [bindMode, setBindMode] = useState(false);
  const [mfaChallenge, setMfaChallenge] = useState<MfaChallenge | null>(null);
  const [idps, setIdps] = useState<AuthIdentityProviderResult[]>([]);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    let active = true;
    void fetchSessionStatus()
      .then(async (status) => {
        if (!active) {
          return;
        }
        if (status?.authenticated) {
          redirectToContinue();
          return;
        }
        const challenge = await fetchMfaChallenge().catch(() => undefined);
        if (!active) {
          return;
        }
        setMfaChallenge(challenge ?? null);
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

      .catch(() => undefined);
    return () => {
      active = false;
    };
  }, []);

  const refreshMfaChallenge = async (): Promise<boolean> => {
    const challenge = await fetchMfaChallenge().catch(() => undefined);
    if (!challenge) {
      return false;
    }
    setMfaChallenge(challenge);
    return true;
  };

  const completeMfa = async (): Promise<void> => {
    if (mfaChallenge?.bindRedirect && window.opener) {
      postPopupMessage(window.opener, JSON.stringify({ success: true }), window.location.origin);
      window.close();
      return;
    }
    const status = await fetchSessionStatus().catch(() => undefined);
    if (status?.status === SESSION_STATUS.REQUIRE_RESET_PASSWORD) {
      redirectTo(buildResetPasswordRedirect(window.location.search, window.location.pathname));
      return;
    }
    redirectToContinue();
  };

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

          result = await authService.login(credentials);
        }
      }
      if (result.success) {
        const status = await fetchSessionStatus().catch(() => undefined);
        if (status?.status === SESSION_STATUS.REQUIRE_RESET_PASSWORD) {
          redirectTo(buildResetPasswordRedirect(window.location.search, window.location.pathname));
          return;
        }
        redirectToContinue();
        return;
      }
      if (result.status === SESSION_STATUS.REQUIRE_MFA) {
        if (!(await refreshMfaChallenge())) {
          message.error(t('pages.login.mfa.load_failed'));
        }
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

      message.error(readErrorMessage(reason) ?? t('pages.login.network-error'));
    } finally {
      setSubmitting(false);
    }
  };

  const openIdp = (idp: AuthIdentityProviderResult): void => {
    if (!idp.authorizationUri) {
      return;
    }
    const expectedOrigin = resolvePopupOrigin(idp.authorizationUri);
    openPopup(idp.authorizationUri, (event, popup) => {
      if (!isTrustedPopupMessage(event, popup, expectedOrigin) || typeof event.data !== 'string') {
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
    mfaChallenge,
    cancelBind: () => setBindMode(false),
    submit,
    completeMfa,
    refreshMfaChallenge,
    openIdp
  };
}
