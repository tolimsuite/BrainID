import { apiBasePath, apiClient, axiosInstance } from '@brainid/api-client';
import type { AuthIdentityProviderResult } from '@brainid/api-client';
import type { AuthResultEnvelope } from '@brainid/site-authentication';
import { aesGcmEncrypt } from '@brainid/site-utils';

import { authService } from '../../requests';

export { authService };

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

async function postForm(url: string, fields: Record<string, string>): Promise<AuthResultEnvelope> {
  const body = new URLSearchParams(fields);
  try {
    const { data } = await axiosInstance.post<AuthResultEnvelope>(url, body, {
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' }
    });
    return data;
  } catch (reason) {
    // Form login failures answer with a 4xx status and a result envelope.
    const envelope = readErrorEnvelope(reason);
    if (envelope) {
      return envelope;
    }
    throw reason;
  }
}

export async function fetchLoginConfig(): Promise<AuthIdentityProviderResult[]> {
  const { data } = await apiClient.loginConfiguration.authLoginConfigGetLoginConfig();
  return data.success ? (data.result?.idps ?? []) : [];
}

export function sendLoginOtp(isMail: boolean, recipient: string): Promise<AuthResultEnvelope> {
  return postForm(`${apiBasePath}/login/${isMail ? 'mail' : 'sms'}/send`, { recipient });
}

export function otpLogin(
  isMail: boolean,
  params: { recipient: string; code: string; rememberMe?: boolean }
): Promise<AuthResultEnvelope> {
  const fields: Record<string, string> = { recipient: params.recipient, code: params.code };
  if (params.rememberMe) {
    fields['remember-me'] = 'true';
  }
  return postForm(`${apiBasePath}/login/otp/${isMail ? 'mail' : 'sms'}`, fields);
}

export async function bindIdp(
  username: string,
  password: string
): Promise<AuthResultEnvelope> {
  const secret = await authService.getLoginSecret();
  if (!secret) {
    throw new Error('Unable to obtain the login secret');
  }
  const encrypted = await aesGcmEncrypt(password, secret);
  return postForm(`${apiBasePath}/login/idp_bind_user`, { username, password: encrypted });
}

export async function sendForgetPasswordCode(recipient: string): Promise<AuthResultEnvelope> {
  const { data } = await apiClient.passwordReset.authPasswordResetForgetPasswordCode({
    recipient
  });
  return data;
}

export async function prepareForgetPassword(
  recipient: string,
  code: string
): Promise<AuthResultEnvelope> {
  const { data } = await apiClient.passwordReset.authPasswordResetPrepareForgetPassword({
    prepareForgetPasswordRequest: { recipient, code }
  });
  return data;
}

export async function resetForgottenPassword(newPassword: string): Promise<AuthResultEnvelope> {
  const { data } = await apiClient.passwordReset.authPasswordResetForgetPassword({
    forgetPasswordRequest: { newPassword }
  });
  return data;
}

export function redirectTo(url: string): void {
  window.location.replace(url);
}

export function redirectToContinue(): void {
  redirectTo(`${apiBasePath}/login/continue`);
}
