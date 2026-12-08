import type { AxiosInstance } from "axios";
import type {
  EmailLoginRequest,
  LoginResponse,
  PasswordLoginRequest,
  PasswordResetApi,
  PasswordResetCodeRequest,
  PasswordResetRequest,
  SessionResponse,
  SessionsApi,
  SmsLoginRequest
} from "@brainid/api-client";

export type BrainIdLoginRequest = PasswordLoginRequest;
export type BrainIdLoginResponse = LoginResponse;
export type BrainIdSmsLoginRequest = SmsLoginRequest;

export type {
  EmailLoginRequest,
  LoginResponse,
  PasswordLoginRequest,
  PasswordResetCodeRequest,
  PasswordResetRequest,
  SessionResponse,
  SmsLoginRequest
} from "@brainid/api-client";

export interface BrainIdAccount {
  id: string;
  loginName: string;
  displayName?: string | null;
  method: string;
}

export interface BrainIdSession extends SessionResponse {
  expiresAt: number;
  account?: BrainIdAccount;
}

export interface SessionStorage {
  get(): BrainIdSession | null;
  set(session: BrainIdSession): void;
  clear(): void;
}

export interface AuthenticationClientOptions {
  baseUrl?: string;
  axiosInstance?: AxiosInstance;
  withCredentials?: boolean;
  storage?: SessionStorage;
  sessionsApi?: SessionsApi;
  passwordResetApi?: PasswordResetApi;
  onSessionChange?: (session: BrainIdSession | null) => void;
}