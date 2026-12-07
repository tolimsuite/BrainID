import type { BrainIdLoginOptions } from '@brainid/authentication';

import dingtalkIcon from '../../assets/providers/dingtalk.svg';
import feishuIcon from '../../assets/providers/feishu.svg';
import wecomIcon from '../../assets/providers/wecom.svg';

export type LoginTab = 'account' | 'email' | 'phone';
export type LoginField = 'identifier' | 'password' | 'otp';
export type LoginFieldError = { field: LoginField; message: string };
export type SocialProvider = { provider: string; nameKey: string; icon?: string };

export const TAB_ORDER: LoginTab[] = ['account', 'email', 'phone'];
export const QR_FAILED_STATES = ['EXPIRED', 'FAILED', 'INVALID', 'UNAVAILABLE'];

export function isLoginTab(value: string): value is LoginTab {
  return value === 'account' || value === 'email' || value === 'phone';
}

const SOCIAL_PROVIDER_UI: Record<string, { nameKey: string; icon?: string }> = {
  wechatopen: { nameKey: 'login.providerWechatOpen' },
  wecom: { nameKey: 'login.providerWecom', icon: wecomIcon },
  feishu: { nameKey: 'login.providerFeishu', icon: feishuIcon },
  dingtalk: { nameKey: 'login.providerDingtalk', icon: dingtalkIcon }
};

export function socialProviders(options: BrainIdLoginOptions | null): SocialProvider[] {
  return Array.from(
    new Set(
      (options?.socialProviders ?? [])
        .map((provider) => provider.trim().toLowerCase())
        .filter((provider) => provider in SOCIAL_PROVIDER_UI)
    )
  ).map((provider) => ({ provider, ...SOCIAL_PROVIDER_UI[provider] }));
}

export function captchaEnabled(options: BrainIdLoginOptions | null): boolean {
  return Boolean(options?.captcha && options.captcha !== 'NONE');
}

export function toCaptchaSource(image: string | undefined): string {
  if (!image) {
    return '';
  }
  return image.startsWith('data:') ? image : `data:image/png;base64,${image}`;
}

export function qrStatusText(state: string, message: string, t: (key: string) => string): string {
  switch (state) {
    case 'PENDING':
      return t('login.qrWaiting');
    case 'SCANNED':
      return t('login.qrScanned');
    case 'EXPIRED':
      return t('login.qrExpired');
    case 'AUTHORIZED':
      return t('login.qrSuccessHint');
    case 'FAILED':
    case 'INVALID':
      return message || t('login.qrFailed');
    case 'UNAVAILABLE':
      return message || t('login.qrUnavailable');
    default:
      return t('common.loading');
  }
}

export function identifierError(tab: LoginTab, value: string, t: (key: string) => string): string {
  const trimmed = value.trim();
  if (!trimmed) {
    return tab === 'account'
      ? t('login.accountPlaceholder')
      : tab === 'email'
        ? t('login.emailPlaceholder')
        : t('login.phonePlaceholder');
  }
  if (tab === 'email' && !/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(trimmed)) {
    return t('login.emailInvalid');
  }
  if (tab === 'phone' && !/^\+?\d{6,15}$/.test(trimmed.replace(/\s/g, ''))) {
    return t('login.phoneInvalid');
  }
  return '';
}
