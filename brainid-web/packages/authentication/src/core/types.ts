import type { AxiosInstance } from 'axios';
import type {
  AuthToken,
  InstitutionSummary,
  LoginOptions,
  LoginRequest,
  OAuthLoginOptions,
  Token,
  UserInfo
} from '@brainid/api-client';

export type BrainIdToken = Token | AuthToken;
export type BrainIdCongressAudience = 'MANAGEMENT' | 'UC';
export type BrainIdLoginRequest = LoginRequest;
export type BrainIdLoginOptions = OAuthLoginOptions;
export type BrainIdManagementLoginOptions = LoginOptions;
export type BrainIdInstitution = InstitutionSummary;
export type BrainIdUserInfo = UserInfo;

export type {
  AuthToken,
  InstitutionSummary,
  LoginOptions,
  LoginRequest,
  OAuthLoginOptions,
  Token,
  UserInfo
};

export type {
  AcceptedAccount,
  Decision,
  DeviceApproval,
  InvitationAcceptance,
  InvitationValidation
} from '@brainid/api-client';

export interface BrainIdUser {
  id?: string;
  username?: string;
  displayName?: string;
  email?: string;
  instId?: string;
  instName?: string;
}

export interface BrainIdSession {
  accessToken: string;
  refreshToken?: string;
  ticket?: string;
  type: string;
  expiresAt: number;
  twoFactor?: number;
  rememberMe?: string;
  passwordSetType?: number;
  authorities: string[];
  user: BrainIdUser;
}

export interface SessionStorageAdapter {
  read(): BrainIdSession | null;
  write(session: BrainIdSession): void;
  clear(): void;
}

export interface AuthenticationClientOptions {
  baseUrl?: string;
  axiosInstance?: AxiosInstance;
  storage?: SessionStorageAdapter;
  withCredentials?: boolean;
}
