import axios, { type AxiosAdapter, type InternalAxiosRequestConfig } from 'axios';
import { beforeEach, describe, expect, it } from 'vitest';

import { apiBasePath } from '../entry/api-client';

const API_PATH = `${apiBasePath}/account/user/password`;
const COOKIE = '__Host-Csrf-Cookie-9gw1t3s3';
const HEADER = 'brainid-csrf';

const requests: InternalAxiosRequestConfig[] = [];

const adapter: AxiosAdapter = async (config) => {
  requests.push(config);
  return { data: null, status: 200, statusText: 'OK', headers: {}, config };
};

function clearCookies(): void {
  for (const cookie of document.cookie.split(';')) {
    const name = cookie.split('=')[0]?.trim();
    if (name) {
      document.cookie = name + '=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/';
    }
  }
}

function csrfHeader(config: InternalAxiosRequestConfig): string | null {
  return (config.headers.get(HEADER) as string | undefined) ?? null;
}

axios.defaults.adapter = adapter;

const { createBrainIdAxiosInstance } = await import('../entry/api-client');

beforeEach(() => {
  clearCookies();
  requests.length = 0;
});

describe('CSRF request interceptor', () => {
  it('attaches the cookie token to mutations under /apis', async () => {
    document.cookie = COOKIE + '=cookie-token; path=/; secure';
    const instance = createBrainIdAxiosInstance();
    await instance.post(API_PATH);
    expect(requests).toHaveLength(1);
    expect(csrfHeader(requests[0]!)).toBe('cookie-token');
  });

  it('attaches the token to every mutation when the cookie is present', async () => {
    document.cookie = COOKIE + '=cookie-token; path=/; secure';
    const instance = createBrainIdAxiosInstance();
    await Promise.all([instance.post(API_PATH), instance.delete(API_PATH)]);
    expect(requests).toHaveLength(2);
    expect(requests.map(csrfHeader)).toEqual(['cookie-token', 'cookie-token']);
  });

  it('leaves safe methods and non-api urls untouched', async () => {
    document.cookie = COOKIE + '=cookie-token; path=/; secure';
    const instance = createBrainIdAxiosInstance();
    await instance.get(API_PATH);
    await instance.post('/other/endpoint');
    expect(requests.every((config) => csrfHeader(config) === null)).toBe(true);
  });

  it('never attaches the token to another origin', async () => {
    document.cookie = COOKIE + '=cookie-token; path=/; secure';
    const instance = createBrainIdAxiosInstance({ baseUrl: 'https://other.example.com' });
    await instance.post(API_PATH);
    expect(requests).toHaveLength(1);
    expect(csrfHeader(requests[0]!)).toBeNull();
  });

  it('attaches the token when the base url resolves to the page origin', async () => {
    document.cookie = COOKIE + '=cookie-token; path=/; secure';
    const instance = createBrainIdAxiosInstance({ baseUrl: document.location.origin });
    await instance.post(API_PATH);
    expect(csrfHeader(requests[0]!)).toBe('cookie-token');
  });
});
