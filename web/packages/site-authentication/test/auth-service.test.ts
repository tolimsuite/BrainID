// @vitest-environment node
import { aesGcmDecrypt } from '@brainid/site-utils';
import axios, { AxiosError, type AxiosAdapter, type InternalAxiosRequestConfig } from 'axios';
import { beforeEach, describe, expect, it } from 'vitest';

import { createAuthService } from '../src/auth-service';
import {
  DEFAULT_CURRENT_USER_URL,
  DEFAULT_LOGIN_URL,
  DEFAULT_LOGOUT_URL,
  DEFAULT_PUBLIC_SECRET_URL
} from '../src/constants';

const SECRET = toBase64(crypto.getRandomValues(new Uint8Array(32)));

function toBase64(bytes: Uint8Array): string {
  let binary = '';
  for (const byte of bytes) {
    binary += String.fromCharCode(byte);
  }
  return btoa(binary);
}

const requests: InternalAxiosRequestConfig[] = [];
let secretResponse: unknown;
let currentUserResponse: unknown;
let loginResponse: unknown;
let logoutResponse: unknown;

const adapter: AxiosAdapter = async (config) => {
  requests.push(config);
  const respond = (data: unknown) => ({
    data,
    status: 200,
    statusText: 'OK',
    headers: {},
    config
  });
  if (config.url?.endsWith('/public_secret')) {
    return respond(secretResponse);
  }
  if (config.url?.endsWith('/session/current_user')) {
    return respond(currentUserResponse);
  }
  if (config.url?.endsWith('/login')) {
    return respond(loginResponse);
  }
  if (config.url?.endsWith('/logout')) {
    return respond(logoutResponse);
  }
  return respond({ success: true });
};

const axiosInstance = axios.create({ adapter });

beforeEach(() => {
  requests.length = 0;
  secretResponse = { success: true, result: { secret: SECRET } };
  currentUserResponse = { success: true, result: { accountId: 'a1', username: 'admin' } };
  loginResponse = { success: true, message: 'ok' };
  logoutResponse = { success: true };
});

describe('AuthService.getCurrentUser', () => {
  it('returns the user from a successful envelope', async () => {
    const service = createAuthService({ axios: axiosInstance });

    await expect(service.getCurrentUser()).resolves.toEqual({
      accountId: 'a1',
      username: 'admin'
    });
    expect(requests[0]?.url).toBe(DEFAULT_CURRENT_USER_URL);
  });

  it('returns undefined when the envelope is not successful', async () => {
    currentUserResponse = { success: false, message: 'anonymous' };
    const service = createAuthService({ axios: axiosInstance });

    await expect(service.getCurrentUser()).resolves.toBeUndefined();
  });
});

describe('AuthService.login', () => {
  it('fetches the login secret, encrypts the password, and posts the form', async () => {
    const service = createAuthService({ axios: axiosInstance });

    const result = await service.login({ username: 'admin', password: 'Passw0rd!' });

    expect(result.success).toBe(true);
    expect(requests).toHaveLength(2);

    const secretRequest = requests[0]!;
    expect(secretRequest.url).toBe(DEFAULT_PUBLIC_SECRET_URL);
    expect(secretRequest.params).toEqual({ type: 'login' });

    const loginRequest = requests[1]!;
    expect(loginRequest.url).toBe(DEFAULT_LOGIN_URL);
    expect(loginRequest.method).toBe('post');

    const body = new URLSearchParams(loginRequest.data as string);
    expect(body.get('username')).toBe('admin');
    expect(body.get('remember-me')).toBeNull();
    await expect(aesGcmDecrypt(body.get('password')!, SECRET)).resolves.toBe('Passw0rd!');
  });

  it('includes the remember-me flag when requested', async () => {
    const service = createAuthService({ axios: axiosInstance });

    await service.login({ username: 'admin', password: 'secret', rememberMe: true });

    const body = new URLSearchParams(requests[1]!.data as string);
    expect(body.get('remember-me')).toBe('true');
  });

  it('forwards the redirect_uri to the login endpoint', async () => {
    const service = createAuthService({ axios: axiosInstance });

    await service.login({
      username: 'admin',
      password: 'secret',
      redirectUri: 'https://app.example.com/callback'
    });

    const body = new URLSearchParams(requests[1]!.data as string);
    expect(body.get('redirect_uri')).toBe('https://app.example.com/callback');
  });

  it('omits the redirect_uri when absent', async () => {
    const service = createAuthService({ axios: axiosInstance });

    await service.login({ username: 'admin', password: 'secret' });

    const body = new URLSearchParams(requests[1]!.data as string);
    expect(body.get('redirect_uri')).toBeNull();
  });

  it('does not post a password when no login secret is available', async () => {
    secretResponse = { success: false };
    const service = createAuthService({ axios: axiosInstance });

    await expect(
      service.login({ username: 'admin', password: 'Passw0rd!' })
    ).rejects.toThrow('Unable to obtain the login secret');
    expect(requests.map((request) => request.url)).toEqual([DEFAULT_PUBLIC_SECRET_URL]);
  });
});

describe('AuthService.login error envelopes', () => {
  it('returns the result envelope when the login api answers with a 4xx', async () => {
    const failingInstance = axios.create({
      adapter: async (config) => {
        if (!config.url?.endsWith('/public_secret')) {
          const response = {
            data: { success: false, status: 'require_user_bind', message: 'require_user_bind' },
            status: 400,
            statusText: 'Bad Request',
            headers: {},
            config
          };
          throw new AxiosError(
            'Request failed with status code 400',
            '400',
            config,
            null,
            response
          );
        }
        return {
          data: { success: true, result: { secret: SECRET } },
          status: 200,
          statusText: 'OK',
          headers: {},
          config
        };
      }
    });
    const service = createAuthService({ axios: failingInstance });

    await expect(service.login({ username: 'admin', password: 'secret' })).resolves.toMatchObject(
      { success: false, status: 'require_user_bind' }
    );
  });
});

describe('AuthService.logout', () => {
  it('posts to the logout url', async () => {
    const service = createAuthService({ axios: axiosInstance });

    const logoutUrl = await service.logout();

    expect(requests[0]?.url).toBe(DEFAULT_LOGOUT_URL);
    expect(requests[0]?.method).toBe('post');
    expect(logoutUrl).toBeUndefined();
  });

  it('returns the SSO logout url from the response envelope', async () => {
    logoutResponse = { success: true, result: { logoutUrl: 'https://sso.example.com/logout' } };
    const service = createAuthService({ axios: axiosInstance });

    const logoutUrl = await service.logout();

    expect(logoutUrl).toBe('https://sso.example.com/logout');
  });
});
