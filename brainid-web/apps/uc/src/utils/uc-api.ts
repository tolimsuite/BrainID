import { authClient } from './client';

const PREFIX = '/apis/brainid.tolim.cn/v1alpha1';

export type UcProfile = {
  username: string;
  displayName?: string;
  nickName?: string;
  givenName?: string;
  familyName?: string;
  webSite?: string;
  locale?: string;
  timeZone?: string;
  preferredLanguage?: string;
};

export type ProfileUpdate = Partial<Omit<UcProfile, 'username'>>;

export type MfaStatus = {
  totpEnabled: boolean;
  digits: number;
  period: number;
  issuer?: string;
};

export type MfaSetup = {
  secret: string;
  otpauthUri: string;
};

export type PasskeyView = {
  id: string;
  credentialId: string;
  displayName?: string;
  deviceType?: string;
  signatureCount: number;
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

export type Socials = {
  providers: string[];
  bindings: { id: string; provider: string; socialUserId?: string }[];
};

export type OauthApproval = {
  clientId: string;
  appName: string;
  iconBase64?: string;
  scopes: string[];
};

async function get<T>(path: string): Promise<T> {
  const response = await authClient.http.get<T>(PREFIX + path);
  return response.data;
}

async function post<T>(path: string, body?: unknown): Promise<T> {
  const response = await authClient.http.post<T>(PREFIX + path, body);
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
  profile: () => get<UcProfile>('/uc/profile'),
  updateProfile: (body: ProfileUpdate) => put<UcProfile>('/uc/profile', body),
  changePassword: (body: {
    oldPassword: string;
    newPassword: string;
    confirmPassword: string;
  }) => post<void>('/uc/password', body),
  mfaStatus: () => get<MfaStatus>('/uc/mfa'),
  mfaGenerate: () => post<MfaSetup>('/uc/mfa/totp/generate'),
  mfaBind: (body: { secret: string; code: string }) =>
    post<void>('/uc/mfa/totp/bind', body),
  mfaUnbind: () => del('/uc/mfa/totp'),
  passkeys: () => get<PasskeyView[]>('/uc/passkeys'),
  passkeyOptions: () => post<PasskeyOptions>('/uc/passkeys/registration/options'),
  passkeyRegister: (body: {
    challengeId: string;
    credentialId: string;
    attestationObject: string;
    clientDataJSON: string;
  }) => post<PasskeyView>('/uc/passkeys/registration', body),
  passkeyDelete: (credentialId: string) =>
    del(`/uc/passkeys/${encodeURIComponent(credentialId)}`),
  socials: () => get<Socials>('/uc/socials'),
  socialAuthorize: (provider: string) =>
    post<{ authorizeUrl: string }>(
      `/uc/socials/${encodeURIComponent(provider)}/authorize`
    ),
  socialDelete: (id: string) => del(`/uc/socials/${encodeURIComponent(id)}`),
  approval: (token: string) =>
    get<OauthApproval>(`/uc/oauth/approval/${encodeURIComponent(token)}`)
};