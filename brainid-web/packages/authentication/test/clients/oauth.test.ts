import axios, { type InternalAxiosRequestConfig } from 'axios';
import { describe, expect, it } from 'vitest';

import { createOAuthAuthenticationClient } from '../../src/clients/oauth';

type StubResponse = { status: number; data: unknown };

function createStub(handler: (config: InternalAxiosRequestConfig) => StubResponse) {
  const requests: InternalAxiosRequestConfig[] = [];
  const instance = axios.create({
    baseURL: 'https://oauth.example.com',
    adapter: async (config) => {
      requests.push(config);
      const response = handler(config);
      return {
        data: response.data,
        status: response.status,
        statusText: 'OK',
        headers: config.headers,
        config
      };
    }
  });
  return { instance, requests };
}

function parseBody(config: InternalAxiosRequestConfig): unknown {
  return typeof config.data === 'string' ? JSON.parse(config.data) : config.data;
}

describe('invitation endpoints', () => {
  it('validates an invitation token', async () => {
    const { instance, requests } = createStub(() => ({
      status: 200,
      data: { valid: true, email: 'invite@example.com', orgId: 'org-1', orgName: 'Example' }
    }));
    const client = createOAuthAuthenticationClient({ axiosInstance: instance });

    const result = await client.validateInvitation('token-1');

    expect(result).toEqual({
      valid: true,
      email: 'invite@example.com',
      orgId: 'org-1',
      orgName: 'Example'
    });
    expect(requests[0]?.method).toBe('get');
    expect(requests[0]?.url).toContain('/apis/brainid.tolim.cn/v1alpha1/sign/invitations/validate');
    expect(requests[0]?.url).toContain('token=token-1');
  });

  it('accepts an invitation with the submitted credentials', async () => {
    const { instance, requests } = createStub(() => ({
      status: 200,
      data: { id: 'user-1', username: 'invite@example.com', email: 'invite@example.com' }
    }));
    const client = createOAuthAuthenticationClient({ axiosInstance: instance });

    const result = await client.acceptInvitation({
      token: 'token-1',
      password: 'secret-pass',
      displayName: 'Invited User'
    });

    expect(result.username).toBe('invite@example.com');
    expect(requests[0]?.method).toBe('post');
    expect(requests[0]?.url).toContain('/apis/brainid.tolim.cn/v1alpha1/sign/invitations/accept');
    expect(parseBody(requests[0]!)).toEqual({
      token: 'token-1',
      password: 'secret-pass',
      displayName: 'Invited User'
    });
  });
});

describe('session refresh', () => {
  it('refreshes from the cookie without a local refresh token', async () => {
    const { instance, requests } = createStub(() => ({
      status: 200,
      data: {
        code: 0,
        data: {
          token: 'access-2',
          expired: 60,
          username: 'alice',
          authorities: []
        }
      }
    }));
    const client = createOAuthAuthenticationClient({ axiosInstance: instance });

    const session = await client.restore();

    expect(requests[0]?.method).toBe('post');
    expect(requests[0]?.url).toContain('/apis/brainid.tolim.cn/v1alpha1/sign/auth/token/refresh');
    expect(parseBody(requests[0]!)).toEqual({ refreshToken: '' });
    expect(session?.accessToken).toBe('access-2');
  });

  it('settles the restore without a session when the cookie is rejected', async () => {
    const { instance } = createStub(() => ({
      status: 401,
      data: { title: 'Unauthorized', status: 401, code: 'UNAUTHORIZED' }
    }));
    const client = createOAuthAuthenticationClient({ axiosInstance: instance });

    await expect(client.restore()).resolves.toBeNull();
    expect(client.session()).toBeNull();
  });
});

describe('device approval endpoints', () => {
  it('describes the approval without sending a current user parameter', async () => {
    const { instance, requests } = createStub(() => ({
      status: 200,
      data: { userCode: 'BCZDFGHJ', clientId: 'cli', clientName: 'CLI', status: 'PENDING' }
    }));
    const client = createOAuthAuthenticationClient({ axiosInstance: instance });

    const result = await client.deviceApproval('BCZDFGHJ');

    expect(result.status).toBe('PENDING');
    expect(requests[0]?.method).toBe('get');
    expect(requests[0]?.url).toContain('/apis/brainid.tolim.cn/v1alpha1/sign/device');
    expect(requests[0]?.url).toContain('user_code=BCZDFGHJ');
    expect(requests[0]?.url).not.toContain('currentUser');
  });

  it('submits an approval decision', async () => {
    const { instance, requests } = createStub(() => ({
      status: 200,
      data: { authReqId: 'cli', status: 'APPROVED' }
    }));
    const client = createOAuthAuthenticationClient({ axiosInstance: instance });

    const result = await client.decideDevice('BCZDFGHJ', true);

    expect(result.status).toBe('APPROVED');
    expect(requests[0]?.method).toBe('post');
    expect(requests[0]?.url).toContain('/apis/brainid.tolim.cn/v1alpha1/sign/device');
    expect(requests[0]?.url).not.toContain('currentUser');
    expect(parseBody(requests[0]!)).toEqual({ userCode: 'BCZDFGHJ', approve: true });
  });
});
