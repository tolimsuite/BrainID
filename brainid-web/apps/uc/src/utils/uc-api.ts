import {
  DefaultApi,
  UCApi,
  type OauthApprovalView,
  type Profile,
  type ProfileUpdate,
  type SetRequest
} from '@brainid/api-client';

import { authClient } from './client';

const ucapi = new UCApi(undefined, '', authClient.http);
const defaultApi = new DefaultApi(undefined, '', authClient.http);

export type UcProfile = Profile & { picture?: string };
export type { ProfileUpdate };

export type MfaStatus = {
  totpEnabled: boolean;
  hotpEnabled?: boolean;
  digits: number;
  period: number;
  issuer?: string;
  recoveryRemaining?: number;
  supported?: string[];
};

export type ContactChallenge = {
  destination?: string;
  expires?: string;
  resendIntervalSeconds?: number;
};

export type RecoveryStatus = {
  remaining?: number;
};

export type RecoveryCodes = {
  codes?: string[];
};

export type MfaSetup = {
  secret?: string;
  otpauthUri?: string;
};

export type PasskeyView = {
  id?: string;
  credentialId?: string;
  displayName?: string;
  deviceType?: string;
  signatureCount?: number;
  createdDate?: string;
  lastUsedDate?: string;
};

export type PasskeyOptions = {
  challenge: string;
  challengeId: string;
  timeout: number;
  attestation: string;
  rp: { name: string; id: string };
  user: { id: string; name: string; displayName: string };
  pubKeyCredParams: { type: string; alg: number }[];
  authenticatorSelection: {
    authenticatorAttachment?: string;
    userVerification?: string;
    requireResidentKey: boolean;
  };
  excludeCredentials: { type: string; id: string }[];
};

export type SocialBinding = {
  id?: string;
  provider?: string;
  socialUserId?: string;
};

export type Socials = {
  providers: string[];
  bindings: SocialBinding[];
};

export type UcToken = {
  id?: string;
  name?: string;
  tokenPrefix?: string;
  scopes?: string[];
  expiresAt?: string;
  lastUsed?: string;
  status?: string;
  createdDate?: string;
};

export type IssuedUcToken = UcToken & { token?: string };

export type UcTokenPage = {
  items: UcToken[];
  page: number;
  size: number;
  total: number;
};

export type AppPasswordStatus = {
  configured: boolean;
  protectedApps: string[];
};

export type PrivacyRequestType = 'EXPORT' | 'DELETE';

export type PrivacyRequest = {
  id?: string;
  type?: string;
  status?: string;
  requestedDate?: string;
  completedDate?: string;
};

export type PrivacyRequestPage = {
  page: number;
  size: number;
  total: number;
  rows: PrivacyRequest[];
};

export type PrivacyExport = {
  generatedAt?: string;
  [key: string]: unknown;
};

export type TrustedDevice = {
  id?: string;
  deviceId?: string;
  name?: string;
  platform?: string;
  trustState?: string;
  lastSeen?: string;
  createdDate?: string;
  revokedDate?: string;
};

export type TrustedDevicePage = {
  page: number;
  size: number;
  total: number;
  rows: TrustedDevice[];
};

export type IdentityVerification = {
  id?: string;
  type?: string;
  provider?: string;
  status?: string;
  score?: number;
  reference?: string;
  detail?: string;
  createdDate?: string;
};

export type OauthApproval = {
  clientId?: string;
  appName?: string;
  iconBase64?: string;
  scopes: string[];
  approvalPrompt?: string;
};

const emptyUser = {};

function normalizeApproval(view: OauthApprovalView): OauthApproval {
  return {
    clientId: view.clientId,
    appName: view.appName,
    iconBase64: view.iconBase64,
    scopes: view.scopes ?? [],
    approvalPrompt: view.approvalPrompt
  };
}

export const ucApi = {
  profile: async () => (await ucapi.ucProfileGet({ currentUser: emptyUser })).data as UcProfile,
  updateProfile: async (body: ProfileUpdate) =>
    (
      await ucapi.ucProfileUpdate({
        currentUser: emptyUser,
        profileUpdate: body
      })
    ).data as UcProfile,
  updateAvatar: async (image: string) =>
    (
      await ucapi.ucProfileAvatarUpdate({
        currentUser: emptyUser,
        avatarUpdate: { image }
      })
    ).data,
  removeAvatar: async () => {
    await ucapi.ucProfileAvatarDelete({ currentUser: emptyUser });
  },
  sendEmailChange: async (value: string, password: string) =>
    (
      await ucapi.ucProfileEmailChangeSend({
        currentUser: emptyUser,
        emailChange: { value, password }
      })
    ).data,
  confirmEmailChange: async (value: string, code: string, password: string) =>
    (
      await ucapi.ucProfileEmailChangeConfirm({
        currentUser: emptyUser,
        emailChangeConfirm: { value, code, password }
      })
    ).data as UcProfile,
  sendMobileChange: async (value: string, password: string) =>
    (
      await ucapi.ucProfileMobileChangeSend({
        currentUser: emptyUser,
        mobileChange: { value, password }
      })
    ).data,
  confirmMobileChange: async (value: string, code: string, password: string) =>
    (
      await ucapi.ucProfileMobileChangeConfirm({
        currentUser: emptyUser,
        mobileChangeConfirm: { value, code, password }
      })
    ).data as UcProfile,
  changePassword: async (body: {
    oldPassword: string;
    newPassword: string;
    confirmPassword: string;
  }) => {
    await ucapi.ucPasswordChange({
      currentUser: emptyUser,
      passwordChange: body
    });
  },
  mfaStatus: async (): Promise<MfaStatus> => {
    const data = (await ucapi.ucMfaStatus({ currentUser: emptyUser })).data;
    return {
      totpEnabled: data.totpEnabled === true,
      digits: data.digits ?? 6,
      period: data.period ?? 30,
      issuer: data.issuer,
      recoveryRemaining: data.recoveryRemaining,
      hotpEnabled: data.hotpEnabled,
      supported: data.supported
    };
  },
  mfaGenerate: async (): Promise<MfaSetup> =>
    (await ucapi.ucMfaTotpGenerate({ currentUser: emptyUser })).data,
  mfaBind: async (body: { secret: string; code: string; password: string }) => {
    await ucapi.ucMfaTotpBind({ currentUser: emptyUser, mfaBind: body });
  },
  mfaUnbind: async (password: string) => {
    await ucapi.ucMfaTotpUnbind({ currentUser: emptyUser, mfaReauth: { password } });
  },
  mfaRecoveryStatus: async (): Promise<RecoveryStatus> =>
    (await ucapi.ucMfaRecoveryStatus({ currentUser: emptyUser })).data as RecoveryStatus,
  mfaRecoveryGenerate: async (): Promise<RecoveryCodes> =>
    (await ucapi.ucMfaRecoveryGenerate({ currentUser: emptyUser })).data as RecoveryCodes,
  mfaRecoveryRevoke: async () => {
    await ucapi.ucMfaRecoveryRevoke({ currentUser: emptyUser });
  },
  passkeys: async () =>
    (await ucapi.ucPasskeyList({ currentUser: emptyUser })).data as unknown as PasskeyView[],
  passkeyOptions: async () =>
    (await ucapi.ucPasskeyRegistrationOptions({ currentUser: emptyUser }))
      .data as unknown as PasskeyOptions,
  passkeyRegister: async (body: {
    challengeId: string;
    credentialId: string;
    attestationObject: string;
    clientDataJSON: string;
  }) =>
    (
      await ucapi.ucPasskeyRegister({
        currentUser: emptyUser,
        passkeyRegistrationFinish: body
      })
    ).data as unknown as PasskeyView,
  passkeyRename: async (credentialId: string, displayName: string) =>
    (
      await ucapi.ucPasskeyRename({
        credentialId,
        currentUser: emptyUser,
        passkeyRename: { displayName }
      })
    ).data as unknown as PasskeyView,
  passkeyDelete: async (credentialId: string) => {
    await ucapi.ucPasskeyDelete({ credentialId, currentUser: emptyUser });
  },
  socials: async (): Promise<Socials> => {
    const data = (await ucapi.ucSocialList({ currentUser: emptyUser })).data;
    return {
      providers: data.providers ?? [],
      bindings: data.bindings ?? []
    };
  },
  socialAuthorize: async (provider: string) => {
    const response = await ucapi.ucSocialAuthorize(
      { currentUser: emptyUser, provider },
      { withCredentials: true }
    );
    return response.data;
  },
  socialDelete: async (id: string) => {
    await ucapi.ucSocialDelete({ currentUser: emptyUser, id });
  },
  approval: async (token: string) =>
    normalizeApproval(
      (
        await ucapi.ucOauthApprovalGet({
          currentUser: emptyUser,
          oauthApproval: token
        })
      ).data
    ),
  approve: async (token: string, approved: boolean, scopes: string[]) =>
    (
      await ucapi.ucApprovalSubmit({
        currentUser: emptyUser,
        oauthApproval: token,
        approvalSubmit: { approved, scopes }
      })
    ).data,
  tokens: async (page = 0, size = 50, q?: string, status?: string): Promise<UcTokenPage> =>
    (await ucapi.ucTokenList({ currentUser: emptyUser, page, size, q, status }))
      .data as UcTokenPage,
  createToken: async (body: { name: string; scopes: string[]; expiresInDays?: number }) =>
    (await ucapi.ucTokenCreate({ currentUser: emptyUser, tokenCreate: body })).data,
  revokeToken: async (id: string) => {
    await ucapi.ucTokenRevoke({ currentUser: emptyUser, id });
  },
  appPasswordStatus: async (): Promise<AppPasswordStatus> =>
    (await ucapi.ucAppPasswordStatus({ currentUser: emptyUser })).data as AppPasswordStatus,
  setAppPassword: async (body: SetRequest): Promise<AppPasswordStatus> =>
    (await ucapi.ucAppPasswordSet({ currentUser: emptyUser, setRequest: body }))
      .data as AppPasswordStatus,
  clearAppPassword: async (): Promise<AppPasswordStatus> =>
    (await ucapi.ucAppPasswordClear({ currentUser: emptyUser })).data as AppPasswordStatus,
  updateProtectedApps: async (appIds: string[]): Promise<AppPasswordStatus> =>
    (
      await ucapi.ucAppPasswordProtectedApps({
        currentUser: emptyUser,
        protectedAppsRequest: { appIds }
      })
    ).data as AppPasswordStatus,
  privacyExport: async (): Promise<PrivacyExport> =>
    (await defaultApi.ucPrivacyExport({ currentUser: emptyUser })).data as PrivacyExport,
  createPrivacyRequest: async (type: PrivacyRequestType, confirm = false) =>
    (
      await defaultApi.ucPrivacyCreate({
        currentUser: emptyUser,
        createRequest: { type, confirm }
      })
    ).data,
  privacyRequests: async (
    page = 1,
    size = 20,
    type?: string,
    status?: string
  ): Promise<PrivacyRequestPage> =>
    (await defaultApi.ucPrivacyRequests({ currentUser: emptyUser, page, size, type, status }))
      .data as PrivacyRequestPage,
  devices: async (page = 1, size = 50, q?: string, state?: string): Promise<TrustedDevicePage> =>
    (await ucapi.ucDeviceList({ currentUser: emptyUser, page, size, q, state }))
      .data as TrustedDevicePage,
  revokeDevice: async (id: string) =>
    (await ucapi.ucDeviceRevoke({ currentUser: emptyUser, id })).data,
  revokeAllDevices: async () =>
    (await ucapi.ucDeviceRevokeAll({ currentUser: emptyUser })).data as { revoked?: number },
  identityStart: async () =>
    (await ucapi.ucIdentityVerificationStart({ currentUser: emptyUser })).data,
  identityComplete: async (reference: string) =>
    (
      await ucapi.ucIdentityVerificationComplete({
        currentUser: emptyUser,
        idvCompleteRequest: { reference }
      })
    ).data,
  identityStatus: async (reference?: string) =>
    (await ucapi.ucIdentityVerificationStatus({ currentUser: emptyUser, reference })).data
};
