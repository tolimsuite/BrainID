import {
  UCApi,
  type OauthApprovalView,
  type Profile,
  type ProfileUpdate
} from '@brainid/api-client';

import { authClient } from './client';

const PREFIX = '/apis/brainid.tolim.cn/v1alpha1';
const ucapi = new UCApi(undefined, '', authClient.http);

export type UcProfile = Profile & { picture?: string };
export type { ProfileUpdate };

export type MfaStatus = {
  totpEnabled: boolean;
  digits: number;
  period: number;
  issuer?: string;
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

async function get<T>(path: string): Promise<T> {
  const response = await authClient.http.get<T>(PREFIX + path);
  return response.data;
}

async function post<T>(path: string, body?: unknown): Promise<T> {
  const response = await authClient.http.post<T>(PREFIX + path, body);
  return response.data;
}

async function patch<T>(path: string, body: unknown): Promise<T> {
  const response = await authClient.http.patch<T>(PREFIX + path, body);
  return response.data;
}

async function put<T>(path: string, body: unknown): Promise<T> {
  const response = await authClient.http.put<T>(PREFIX + path, body);
  return response.data;
}

async function del(path: string): Promise<void> {
  await authClient.http.delete(PREFIX + path);
}

export const ucApi = {
  profile: async () =>
    (await ucapi.ucProfileGet({ currentUser: emptyUser })).data as UcProfile,
  updateProfile: async (body: ProfileUpdate) =>
    (await ucapi.ucProfileUpdate({
      currentUser: emptyUser,
      profileUpdate: body
    })).data as UcProfile,
  updateAvatar: (image: string) => put<UcProfile>('/uc/profile/avatar', { image }),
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
      issuer: data.issuer
    };
  },
  mfaGenerate: async (): Promise<MfaSetup> =>
    (await ucapi.ucMfaTotpGenerate({ currentUser: emptyUser })).data,
  mfaBind: async (body: { secret: string; code: string }) => {
    await ucapi.ucMfaTotpBind({ currentUser: emptyUser, mfaBind: body });
  },
  mfaUnbind: async () => {
    await ucapi.ucMfaTotpUnbind({ currentUser: emptyUser });
  },
  passkeys: () => get<PasskeyView[]>('/uc/passkeys'),
  passkeyOptions: () => post<PasskeyOptions>('/uc/passkeys/registration/options'),
  passkeyRegister: (body: {
    challengeId: string;
    credentialId: string;
    attestationObject: string;
    clientDataJSON: string;
  }) => post<PasskeyView>('/uc/passkeys/registration', body),
  passkeyRename: (credentialId: string, displayName: string) =>
    patch<PasskeyView>(`/uc/passkeys/${encodeURIComponent(credentialId)}`, {
      displayName
    }),
  passkeyDelete: (credentialId: string) =>
    del(`/uc/passkeys/${encodeURIComponent(credentialId)}`),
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
      (await ucapi.ucOauthApprovalGet({
        currentUser: emptyUser,
        oauthApproval: token
      })).data
    ),
  approve: async (token: string, approved: boolean, scopes: string[]) =>
    (
      await ucapi.ucApprovalSubmit({
        currentUser: emptyUser,
        oauthApproval: token,
        approvalSubmit: { approved, scopes }
      })
    ).data
};