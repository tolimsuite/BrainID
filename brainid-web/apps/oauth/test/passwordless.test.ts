import { describe, expect, it } from 'vitest';

import { describeError } from '../src/utils/errors';
import {
  FACE_IMAGE_MAX_BYTES,
  emailOtpSendPath,
  emailOtpVerifyPath,
  faceImageBase64,
  faceSessionFromView,
  faceVerifyPath,
  faceVerifyStreamPath,
  magicLinkConsumeUrl,
  magicLinkPath,
  readMagicLinkToken,
  requestEmailOtp,
  requestMagicLink,
  searchWithoutMagicToken,
  verifyEmailOtp,
  verifyFaceLogin,
  verifyFaceStream
} from '../src/utils/passwordless';

const tokenPayload = {
  twoFactor: 0,
  ticket: 'ticket-1',
  type: 'Bearer',
  token: 'access-token',
  refresh_token: 'refresh-token',
  expired: 3600,
  username: 'alice'
};

function jsonResponse(status: number, payload: unknown): Response {
  return {
    ok: status >= 200 && status < 300,
    status,
    json: async () => payload
  } as Response;
}

describe('passwordless endpoints', () => {
  it('builds the sign API paths for magic link, email otp, and face verification', () => {
    expect(magicLinkPath()).toBe('/apis/brainid.tolim.cn/v1alpha1/sign/passwordless/magic-link');
    expect(emailOtpSendPath()).toBe(
      '/apis/brainid.tolim.cn/v1alpha1/sign/passwordless/email-otp/send'
    );
    expect(emailOtpVerifyPath()).toBe(
      '/apis/brainid.tolim.cn/v1alpha1/sign/passwordless/email-otp/verify'
    );
    expect(faceVerifyPath()).toBe('/apis/brainid.tolim.cn/v1alpha1/sign/face/verify');
    expect(faceVerifyStreamPath()).toBe(
      '/apis/brainid.tolim.cn/v1alpha1/sign/face/verify/stream'
    );
  });

  it('builds the magic link consume url with an encoded token and redirect', () => {
    expect(magicLinkConsumeUrl('https://oauth.example.com', 'tok en')).toBe(
      'https://oauth.example.com/apis/brainid.tolim.cn/v1alpha1/sign/passwordless/magic-link/consume?token=tok+en'
    );
    expect(magicLinkConsumeUrl('https://oauth.example.com', 'abc', '/login?appId=app-1')).toBe(
      'https://oauth.example.com/apis/brainid.tolim.cn/v1alpha1/sign/passwordless/magic-link/consume?token=abc&redirect=%2Flogin%3FappId%3Dapp-1'
    );
  });

  it('reads a non-blank magic link token from the page search', () => {
    expect(readMagicLinkToken('?token=abc&redirect_uri=https%3A%2F%2Fapp.example.com')).toBe('abc');
    expect(readMagicLinkToken('?token=%20%20')).toBeNull();
    expect(readMagicLinkToken('?redirect_uri=%2Fconsole')).toBeNull();
    expect(readMagicLinkToken('')).toBeNull();
  });

  it('keeps the other search parameters when the token is removed', () => {
    expect(searchWithoutMagicToken('?token=abc&appId=app-1')).toBe('?appId=app-1');
    expect(searchWithoutMagicToken('?token=abc')).toBe('');
    expect(searchWithoutMagicToken('')).toBe('');
  });
});

describe('magic link request', () => {
  it('posts the trimmed account to the magic link endpoint', async () => {
    const calls: { url: string; init?: RequestInit }[] = [];
    const http = async (url: string, init?: RequestInit) => {
      calls.push({ url, init });
      return jsonResponse(200, { code: 0, message: 'Accepted', data: null });
    };

    await requestMagicLink('  Alice@example.com ', http);

    expect(calls).toHaveLength(1);
    expect(calls[0]?.url).toBe(magicLinkPath());
    expect(calls[0]?.init?.method).toBe('POST');
    expect(JSON.parse(String(calls[0]?.init?.body))).toEqual({ account: 'Alice@example.com' });
  });

  it('rejects envelopes that do not report success', async () => {
    const http = async () => jsonResponse(200, { code: 2, message: 'Rejected', data: null });

    await expect(requestMagicLink('alice', http)).rejects.toThrow('Rejected');
  });

  it('surfaces the problem detail from error responses', async () => {
    const http = async () =>
      jsonResponse(400, {
        title: 'Bad Request',
        detail: 'Please wait before requesting another code'
      });

    const error = await requestEmailOtp('alice', http).catch((reason: unknown) => reason);

    expect(describeError(error, 'fallback')).toBe('Please wait before requesting another code');
  });
});

describe('email otp verification', () => {
  it('posts the account and code and maps the envelope token to a session', async () => {
    const calls: { url: string; init?: RequestInit }[] = [];
    const http = async (url: string, init?: RequestInit) => {
      calls.push({ url, init });
      return jsonResponse(200, { code: 0, data: tokenPayload });
    };

    const session = await verifyEmailOtp('alice', ' 123456 ', http);

    expect(calls[0]?.url).toBe(emailOtpVerifyPath());
    expect(JSON.parse(String(calls[0]?.init?.body))).toEqual({
      account: 'alice',
      code: '123456'
    });
    expect(session.accessToken).toBe('access-token');
    expect(session).not.toHaveProperty('refreshToken');
    expect(session.user.username).toBe('alice');
  });

  it('rejects invalid verification codes', async () => {
    const http = async () => jsonResponse(400, { detail: 'The verification code is invalid' });

    await expect(verifyEmailOtp('alice', '000000', http)).rejects.toThrow(
      'The verification code is invalid'
    );
  });

  it('rejects envelopes without an access token', async () => {
    const http = async () => jsonResponse(200, { code: 0, data: null });

    await expect(verifyEmailOtp('alice', '123456', http)).rejects.toThrow();
  });
});

describe('face verification', () => {
  it('builds the session from a matched face view', () => {
    expect(faceSessionFromView({ matched: true, score: 0.98, token: tokenPayload })).toMatchObject({
      accessToken: 'access-token'
    });
  });

  it('returns null for unmatched or malformed face views', () => {
    expect(faceSessionFromView({ matched: false, score: 0.1, token: tokenPayload })).toBeNull();
    expect(faceSessionFromView({ matched: true })).toBeNull();
    expect(faceSessionFromView({ matched: true, token: { token: '' } })).toBeNull();
    expect(faceSessionFromView(null)).toBeNull();
    expect(faceSessionFromView('invalid')).toBeNull();
  });

  it('posts the username and base64 image and resolves a session', async () => {
    const calls: { url: string; init?: RequestInit }[] = [];
    const http = async (url: string, init?: RequestInit) => {
      calls.push({ url, init });
      return jsonResponse(200, { matched: true, score: 0.98, token: tokenPayload });
    };

    const session = await verifyFaceLogin(' alice ', 'QUJD', http);

    expect(calls[0]?.url).toBe(faceVerifyPath());
    expect(JSON.parse(String(calls[0]?.init?.body))).toEqual({
      username: 'alice',
      imageBase64: 'QUJD'
    });
    expect(session.accessToken).toBe('access-token');
  });

  it('rejects when the face view is not matched', async () => {
    const http = async () => jsonResponse(200, { matched: false, score: 0.1, token: null });

    await expect(verifyFaceLogin('alice', 'QUJD', http)).rejects.toThrow(
      'Face verification failed'
    );
  });

  it('strips the data url prefix before sending the image', () => {
    expect(faceImageBase64('data:image/png;base64,QUJD')).toBe('QUJD');
    expect(faceImageBase64('QUJD')).toBe('QUJD');
    expect(FACE_IMAGE_MAX_BYTES).toBe(2 * 1024 * 1024);
  });

  it('posts a multi-frame batch to the stream endpoint and resolves a session on a match', async () => {
    const calls: { url: string; init?: RequestInit }[] = [];
    const http = async (url: string, init?: RequestInit) => {
      calls.push({ url, init });
      return jsonResponse(200, {
        matched: true,
        score: 0.97,
        framesEvaluated: 2,
        token: tokenPayload
      });
    };

    const session = await verifyFaceStream(' alice ', ['QUJD', 'REVG'], http);

    expect(calls[0]?.url).toBe(faceVerifyStreamPath());
    expect(JSON.parse(String(calls[0]?.init?.body))).toEqual({
      username: 'alice',
      framesBase64: ['QUJD', 'REVG']
    });
    expect(session?.accessToken).toBe('access-token');
  });

  it('resolves null while the stream has not matched yet', async () => {
    const http = async () =>
      jsonResponse(200, { matched: false, score: 0.2, framesEvaluated: 3, token: null });

    await expect(verifyFaceStream('alice', ['QUJD'], http)).resolves.toBeNull();
  });
});
