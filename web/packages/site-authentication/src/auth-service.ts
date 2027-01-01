import type { CurrentUserResult } from '@brainid/api-client';
import { aesGcmEncrypt } from '@brainid/site-utils';
import type { AxiosInstance } from 'axios';

import {
  DEFAULT_CURRENT_USER_URL,
  DEFAULT_LOGIN_URL,
  DEFAULT_LOGOUT_URL,
  DEFAULT_PUBLIC_SECRET_URL
} from './constants';
import type { AuthResultEnvelope, AuthServiceLike, LoginCredentials } from './types';

export interface AuthServiceOptions {
  axios: AxiosInstance;
  loginUrl?: string;
  logoutUrl?: string;
  publicSecretUrl?: string;
  currentUserUrl?: string;
}

function readErrorEnvelope(reason: unknown): AuthResultEnvelope | undefined {
  if (typeof reason !== 'object' || reason === null || !('response' in reason)) {
    return undefined;
  }
  const data = (reason as { response?: { data?: unknown } }).response?.data;
  if (typeof data !== 'object' || data === null) {
    return undefined;
  }
  return data as AuthResultEnvelope;
}

export class AuthService implements AuthServiceLike {
  private readonly axios: AxiosInstance;
  private readonly loginUrl: string;
  private readonly logoutUrl: string;
  private readonly publicSecretUrl: string;
  private readonly currentUserUrl: string;

  constructor(options: AuthServiceOptions) {
    this.axios = options.axios;
    this.loginUrl = options.loginUrl ?? DEFAULT_LOGIN_URL;
    this.logoutUrl = options.logoutUrl ?? DEFAULT_LOGOUT_URL;
    this.publicSecretUrl = options.publicSecretUrl ?? DEFAULT_PUBLIC_SECRET_URL;
    this.currentUserUrl = options.currentUserUrl ?? DEFAULT_CURRENT_USER_URL;
  }

  async getCurrentUser(): Promise<CurrentUserResult | undefined> {
    const response = await this.axios.get<AuthResultEnvelope<CurrentUserResult>>(
      this.currentUserUrl
    );
    return response.data.success ? response.data.result : undefined;
  }

  async getLoginSecret(): Promise<string | undefined> {
    const response = await this.axios.get<AuthResultEnvelope<{ secret?: string }>>(
      this.publicSecretUrl,
      { params: { type: 'login' } }
    );
    return response.data.success ? response.data.result?.secret : undefined;
  }

  // Password encryption is log-redaction defense-in-depth; server TLS, CSRF and Argon2 remain the controls.
  async login(credentials: LoginCredentials): Promise<AuthResultEnvelope> {
    const secret = await this.getLoginSecret();
    if (!secret) {
      throw new Error('Unable to obtain the login secret');
    }
    const password = await aesGcmEncrypt(credentials.password, secret);
    const body = new URLSearchParams();
    body.set('username', credentials.username);
    body.set('password', password);
    if (credentials.rememberMe) {
      body.set('remember-me', 'true');
    }
    if (credentials.redirectUri) {
      body.set('redirect_uri', credentials.redirectUri);
    }
    try {
      const response = await this.axios.post<AuthResultEnvelope>(this.loginUrl, body, {
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' }
      });
      return response.data;
    } catch (reason) {

      const envelope = readErrorEnvelope(reason);
      if (envelope) {
        return envelope;
      }
      throw reason;
    }
  }

  async logout(): Promise<string | undefined> {
    const response = await this.axios.post<AuthResultEnvelope<{ logoutUrl?: string }>>(
      this.logoutUrl
    );
    return response.data?.result?.logoutUrl;
  }
}

export function createAuthService(options: AuthServiceOptions): AuthService {
  return new AuthService(options);
}
