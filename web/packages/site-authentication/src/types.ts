import type { CurrentUserResult } from '@brainid/api-client';

export interface AuthResultEnvelope<T = unknown> {
  success?: boolean;
  status?: string;
  message?: string;
  result?: T;
}

export interface LoginCredentials {
  username: string;
  password: string;
  rememberMe?: boolean;
  redirectUri?: string;
}

export interface AuthServiceLike {
  getCurrentUser(): Promise<CurrentUserResult | undefined>;
  login(credentials: LoginCredentials): Promise<AuthResultEnvelope>;
  logout(): Promise<string | undefined>;
}
