import axios, { type AxiosAdapter, type InternalAxiosRequestConfig } from 'axios';
import { beforeEach, describe, expect, it } from 'vitest';

const CSRF_PATH = '/apis/brainid.tolim.cn/v1alpha1/uc/csrf';
const API_PATH = '/apis/brainid.tolim.cn/v1alpha1/uc/password';
const HEADER = 'X-XSRF-TOKEN';

const requests: InternalAxiosRequestConfig[] = [];

const adapter: AxiosAdapter = async (config) => {
  requests.push(config);
  if (config.url === CSRF_PATH) {
    document.cookie = 'XSRF-TOKEN=server-token; path=/';
  }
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

function csrfPreflights(): InternalAxiosRequestConfig[] {
  return requests.filter((config) => config.url === CSRF_PATH);
}

axios.defaults.adapter = adapter;

const { createBrainIdAxiosInstance } = await import('../entry/api-client');

beforeEach(() => {
  clearCookies();
  requests.length = 0;
});

describe('CSRF request interceptor', () => {
  it('attaches the cookie token to mutations under /apis', async () => {
    document.cookie = 'XSRF-TOKEN=cookie-token; path=/';
    const instance = createBrainIdAxiosInstance();
    await instance.post(API_PATH);
    expect(requests).toHaveLength(1);
    expect(csrfHeader(requests[0]!)).toBe('cookie-token');
  });

  it('preflights once for concurrent mutations without a cookie', async () => {
    const instance = createBrainIdAxiosInstance();
    await Promise.all([instance.post(API_PATH), instance.delete(API_PATH)]);
    expect(csrfPreflights()).toHaveLength(1);
    const mutations = requests.filter((config) => config.url === API_PATH);
    expect(mutations).toHaveLength(2);
    expect(mutations.map(csrfHeader)).toEqual(['server-token', 'server-token']);
  });

  it('leaves safe methods and non-api urls untouched', async () => {
    document.cookie = 'XSRF-TOKEN=cookie-token; path=/';
    const instance = createBrainIdAxiosInstance();
    await instance.get(API_PATH);
    await instance.post('/other/endpoint');
    expect(csrfPreflights()).toHaveLength(0);
    expect(requests.every((config) => csrfHeader(config) === null)).toBe(true);
  });

  it('never attaches the token to another origin', async () => {
    document.cookie = 'XSRF-TOKEN=cookie-token; path=/';
    const instance = createBrainIdAxiosInstance({ baseUrl: 'https://other.example.com' });
    await instance.post(API_PATH);
    expect(requests).toHaveLength(1);
    expect(csrfHeader(requests[0]!)).toBeNull();
    expect(csrfPreflights()).toHaveLength(0);
  });

  it('attaches the token when the base url resolves to the page origin', async () => {
    document.cookie = 'XSRF-TOKEN=cookie-token; path=/';
    const instance = createBrainIdAxiosInstance({ baseUrl: document.location.origin });
    await instance.post(API_PATH);
    expect(csrfHeader(requests[0]!)).toBe('cookie-token');
  });
});
