import {
  AuthenticationError,
  toSession,
  unwrap,
  type BrainIdSession,
  type BrainIdToken,
  type Envelope
} from '@brainid/authentication';

const SIGN_API_PREFIX = '/apis/brainid.tolim.cn/v1alpha1';

export const FACE_IMAGE_MAX_BYTES = 2 * 1024 * 1024;

export type SignFetch = (input: string, init?: RequestInit) => Promise<Response>;

export function magicLinkPath(): string {
  return `${SIGN_API_PREFIX}/sign/passwordless/magic-link`;
}

export function magicLinkConsumeUrl(origin: string, token: string, redirectPath?: string): string {
  const params = new URLSearchParams({ token });
  if (redirectPath) {
    params.set('redirect', redirectPath);
  }
  return `${origin}${magicLinkPath()}/consume?${params.toString()}`;
}

export function emailOtpSendPath(): string {
  return `${SIGN_API_PREFIX}/sign/passwordless/email-otp/send`;
}

export function emailOtpVerifyPath(): string {
  return `${SIGN_API_PREFIX}/sign/passwordless/email-otp/verify`;
}

export function faceVerifyPath(): string {
  return `${SIGN_API_PREFIX}/sign/face/verify`;
}

export function faceVerifyStreamPath(): string {
  return `${SIGN_API_PREFIX}/sign/face/verify/stream`;
}

export function readMagicLinkToken(search: string): string | null {
  const token = new URLSearchParams(search).get('token')?.trim();
  return token ? token : null;
}

export function searchWithoutMagicToken(search: string): string {
  const params = new URLSearchParams(search);
  params.delete('token');
  const rest = params.toString();
  return rest ? `?${rest}` : '';
}

export function faceImageBase64(dataUrl: string): string {
  const separator = dataUrl.indexOf(',');
  return separator >= 0 ? dataUrl.slice(separator + 1) : dataUrl;
}

export class SignRequestError extends Error {
  readonly response: { status: number; data: unknown };

  constructor(status: number, data: unknown) {
    super(problemMessage(data) ?? '');
    this.name = 'SignRequestError';
    this.response = { status, data };
  }
}

function problemMessage(data: unknown): string | undefined {
  if (!data || typeof data !== 'object') {
    return undefined;
  }
  const problem = data as Record<string, unknown>;
  for (const key of ['message', 'detail', 'title']) {
    const value = problem[key];
    if (typeof value === 'string' && value) {
      return value;
    }
  }
  return undefined;
}

async function readJson(response: Response): Promise<unknown> {
  try {
    return await response.json();
  } catch {
    return null;
  }
}

async function postJson(path: string, body: unknown, http: SignFetch): Promise<unknown> {
  const response = await http(path, {
    method: 'POST',
    credentials: 'same-origin',
    headers: { Accept: 'application/json', 'Content-Type': 'application/json' },
    body: JSON.stringify(body)
  });
  const payload = await readJson(response);
  if (!response.ok) {
    throw new SignRequestError(response.status, payload);
  }
  return payload;
}

export async function requestMagicLink(account: string, http: SignFetch = fetch): Promise<void> {
  const payload = await postJson(magicLinkPath(), { account: account.trim() }, http);
  unwrap(payload as Envelope<null>);
}

export async function requestEmailOtp(account: string, http: SignFetch = fetch): Promise<void> {
  const payload = await postJson(emailOtpSendPath(), { account: account.trim() }, http);
  unwrap(payload as Envelope<null>);
}

export async function verifyEmailOtp(
  account: string,
  code: string,
  http: SignFetch = fetch
): Promise<BrainIdSession> {
  const payload = await postJson(
    emailOtpVerifyPath(),
    { account: account.trim(), code: code.trim() },
    http
  );
  return toSession(unwrap(payload as Envelope<BrainIdToken>));
}

export function faceSessionFromView(payload: unknown): BrainIdSession | null {
  if (!payload || typeof payload !== 'object') {
    return null;
  }
  const view = payload as { matched?: unknown; token?: unknown };
  if (view.matched !== true) {
    return null;
  }
  try {
    return toSession(view.token as BrainIdToken);
  } catch {
    return null;
  }
}

export async function verifyFaceLogin(
  username: string,
  imageBase64: string,
  http: SignFetch = fetch
): Promise<BrainIdSession> {
  const payload = await postJson(
    faceVerifyPath(),
    { username: username.trim(), imageBase64 },
    http
  );
  const session = faceSessionFromView(payload);
  if (!session) {
    throw new AuthenticationError('Face verification failed');
  }
  return session;
}

export async function verifyFaceStream(
  username: string,
  framesBase64: string[],
  http: SignFetch = fetch
): Promise<BrainIdSession | null> {
  const payload = await postJson(
    faceVerifyStreamPath(),
    { username: username.trim(), framesBase64 },
    http
  );
  return faceSessionFromView(payload);
}
