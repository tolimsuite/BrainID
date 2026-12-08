import type { AxiosInstance } from "axios";
import type {
  PasswordLoginRequest,
  PasswordLoginResponse,
  SessionResponse,
  SessionsApi
} from "@brainid/api-client";

export type BrainIdLoginRequest = PasswordLoginRequest;
export type BrainIdLoginResponse = PasswordLoginResponse;

export type {
  PasswordLoginRequest,
  PasswordLoginResponse,
  SessionResponse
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
  onSessionChange?: (session: BrainIdSession | null) => void;
}