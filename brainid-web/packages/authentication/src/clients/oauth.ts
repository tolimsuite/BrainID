import {
  AccountLifecycleApi,
  CaptchaApi,
  LoginApi,
  Oauth20DeviceApprovalApi,
  QrCodeLoginApi,
  SocialLoginApi
} from '@brainid/api-client';
import type { PasswordResetConfirm, RefreshTokenRequest, Ticket } from '@brainid/api-client';

import { toSession, unwrap } from '../core/envelope';
import { TokenRefreshError } from '../core/errors';
import { TokenStore } from '../core/token-store';
import { createAuthenticationHttpClient } from '../http/client';
import type {
  AcceptedAccount,
  AuthenticationClientOptions,
  BrainIdCongressAudience,
  BrainIdInstitution,
  BrainIdLoginOptions,
  BrainIdLoginRequest,
  BrainIdSession,
  BrainIdToken,
  Decision,
  DeviceApproval,
  InvitationAcceptance,
  InvitationValidation,
  UserInfo
} from '../core/types';

const COOKIE_REFRESH_REQUEST: RefreshTokenRequest = { refreshToken: '' };

export function createOAuthAuthenticationClient(options: AuthenticationClientOptions = {}) {
  const store = new TokenStore();
  const http = createAuthenticationHttpClient(options, store);
  const loginApi = new LoginApi(undefined, http.defaults.baseURL ?? '', http);
  const captchaApi = new CaptchaApi(undefined, http.defaults.baseURL ?? '', http);
  const qrCodeApi = new QrCodeLoginApi(undefined, http.defaults.baseURL ?? '', http);
  const socialLoginApi = new SocialLoginApi(undefined, http.defaults.baseURL ?? '', http);
  const accountLifecycleApi = new AccountLifecycleApi(undefined, http.defaults.baseURL ?? '', http);
  const deviceApprovalApi = new Oauth20DeviceApprovalApi(
    undefined,
    http.defaults.baseURL ?? '',
    http
  );
  let refreshPromise: Promise<BrainIdSession> | null = null;

  function persist(token: BrainIdToken | undefined): BrainIdSession {
    const session = toSession(token);
    store.set(session);
    return session;
  }

  async function loginOptions(): Promise<BrainIdLoginOptions> {
    return unwrap((await loginApi.signOptions()).data);
  }

  async function institution(): Promise<BrainIdInstitution> {
    return unwrap((await loginApi.signInstitution()).data);
  }

  async function captcha(type: string, state: string) {
    return unwrap((await captchaApi.getSignCaptcha({ captcha: type, state })).data);
  }

  async function socialAuthorize(provider: string): Promise<string> {
    const data = unwrap(
      (await socialLoginApi.getSignLogonOauth20AuthorizeByProvider({ provider })).data
    ) as unknown;
    if (typeof data !== 'string' || !data) {
      throw new Error('Unable to start social sign-in');
    }
    return data;
  }

  async function socialCallback(
    provider: string,
    params: Record<string, string>
  ): Promise<BrainIdSession> {
    const token = unwrap(
      (await socialLoginApi.getSignLogonOauth20CallbackByProvider({ provider }, { params })).data
    );
    return persist(token);
  }

  async function sendMobileCode(mobile: string, state: string): Promise<void> {
    unwrap((await loginApi.signSendMobileOtp({ otpRequest: { mobile, state } })).data);
  }

  async function sendPasswordResetCode(account: string, state: string): Promise<void> {
    unwrap(
      (await loginApi.signSendPasswordResetCode({ passwordResetRequest: { account, state } })).data
    );
  }

  async function resetPassword(request: PasswordResetConfirm): Promise<void> {
    unwrap((await loginApi.signResetPassword({ passwordResetConfirm: request })).data);
  }

  async function rememberMe(): Promise<BrainIdSession | null> {
    const token = unwrap((await loginApi.signRememberMe()).data);
    return token ? persist(token) : null;
  }

  async function qrTicket(): Promise<Ticket> {
    return unwrap((await qrCodeApi.postSignLogonQrcode()).data);
  }

  async function qrStatus(ticket: string, pollToken: string) {
    const status = unwrap((await qrCodeApi.getSignLogonQrcodeStatus({ ticket, pollToken })).data);
    if (status.status === 'AUTHORIZED' && status.token) {
      return { status: status.status, session: persist(status.token) };
    }
    return { status: status.status, message: status.message };
  }

  async function signIn(request: BrainIdLoginRequest): Promise<BrainIdSession> {
    return persist(unwrap((await loginApi.signSignIn({ oAuthLoginRequest: request })).data));
  }

  async function completeMfa(request: BrainIdLoginRequest): Promise<BrainIdSession> {
    return persist(unwrap((await loginApi.signMfa({ oAuthLoginRequest: request })).data));
  }

  async function trust(ticket: string): Promise<BrainIdSession> {
    return persist(unwrap((await loginApi.signTrust({ ticket })).data));
  }

  async function currentSession(): Promise<BrainIdSession | null> {
    const token = unwrap((await loginApi.signCurrentSession()).data);
    return token ? persist(token) : null;
  }

  async function createCongress(audience: BrainIdCongressAudience): Promise<string> {
    return unwrap((await loginApi.signCongress({ audience })).data);
  }

  async function validateInvitation(token: string): Promise<InvitationValidation> {
    return (await accountLifecycleApi.signInvitationValidate({ token })).data;
  }

  async function acceptInvitation(request: InvitationAcceptance): Promise<AcceptedAccount> {
    return (await accountLifecycleApi.signInvitationAccept({ invitationAcceptance: request })).data;
  }

  // The server resolves the current user from the session; the generated client only models it as a
  // required parameter, so an empty placeholder serializes to no query values.
  const sessionPlaceholder = {} as UserInfo;

  async function deviceApproval(userCode: string): Promise<DeviceApproval> {
    return (
      await deviceApprovalApi.oauthDeviceApprovalGet({
        userCode,
        currentUser: sessionPlaceholder
      })
    ).data;
  }

  async function decideDevice(userCode: string, approve: boolean): Promise<Decision> {
    return (
      await deviceApprovalApi.oauthDeviceApprovalSubmit({
        currentUser: sessionPlaceholder,
        deviceApprovalSubmit: { userCode, approve }
      })
    ).data;
  }

  async function logout(): Promise<void> {
    try {
      await loginApi.signLogout({});
    } finally {
      store.clear();
    }
  }

  async function refresh(): Promise<BrainIdSession> {
    if (refreshPromise) {
      return refreshPromise;
    }
    refreshPromise = (async () => {
      try {
        return persist(
          unwrap(
            (await loginApi.signRefreshPost({ refreshTokenRequest: COOKIE_REFRESH_REQUEST })).data
          )
        );
      } catch (error) {
        store.clear();
        throw error instanceof TokenRefreshError
          ? error
          : new TokenRefreshError(
              error instanceof Error ? error.message : undefined,
              error instanceof Error ? { cause: error } : undefined
            );
      }
    })().finally(() => {
      refreshPromise = null;
    });
    return refreshPromise;
  }

  async function restore(): Promise<BrainIdSession | null> {
    const current = store.current;
    if (current && !store.isExpired()) {
      return current;
    }
    try {
      return await refresh();
    } catch {
      return null;
    }
  }

  return {
    loginOptions,
    institution,
    captcha,
    socialAuthorize,
    socialCallback,
    sendMobileCode,
    sendPasswordResetCode,
    resetPassword,
    rememberMe,
    qrTicket,
    qrStatus,
    signIn,
    currentSession,
    completeMfa,
    trust,
    createCongress,
    validateInvitation,
    acceptInvitation,
    deviceApproval,
    decideDevice,
    logout,
    refresh,
    restore,
    session: () => store.current,
    accessToken: () => store.accessToken,
    isAuthenticated: () => store.current !== null,
    isExpired: (skewMs = 0) => store.isExpired(Date.now() + skewMs),
    clear: () => store.clear(),
    http
  };
}

export type OAuthAuthenticationClient = ReturnType<typeof createOAuthAuthenticationClient>;
