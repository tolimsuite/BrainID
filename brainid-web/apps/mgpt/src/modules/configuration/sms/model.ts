import type { SmsProvider } from '@brainid/api-client';

export const PROVIDER_OPTIONS: ReadonlyArray<{ value: string; labelKey: string }> = [
  { value: 'aliyun', labelKey: 'smsSettings.providers.aliyun' },
  { value: 'tencentcloud', labelKey: 'smsSettings.providers.tencentcloud' },
  { value: 'neteasesms', labelKey: 'smsSettings.providers.neteasesms' },
  { value: 'email', labelKey: 'smsSettings.providers.email' }
];

export type SelectOption = { value: string; label: string };

export type SmsSettingsForm = {
  provider: string;
  providerName: string;
  appKey: string;
  appSecret: string;
  templateId: string;
  signName: string;
  smsSdkAppId: string;
  message: string;
  status: string;
  description: string;
};

export function emptySmsSettingsForm(): SmsSettingsForm {
  return {
    provider: 'aliyun',
    providerName: '',
    appKey: '',
    appSecret: '',
    templateId: '',
    signName: '',
    smsSdkAppId: '',
    message: '',
    status: '1',
    description: ''
  };
}

export function toSmsSettingsForm(provider: SmsProvider): SmsSettingsForm {
  return {
    provider: provider.provider || 'aliyun',
    providerName: provider.providerName ?? '',
    appKey: provider.appKey ?? '',
    appSecret: provider.appSecret ?? '',
    templateId: provider.templateId ?? '',
    signName: provider.signName ?? '',
    smsSdkAppId: provider.smsSdkAppId ?? '',
    message: provider.message ?? '',
    status: String(provider.status === 0 ? 0 : 1),
    description: provider.description ?? ''
  };
}

export function isEmailProvider(provider: string): boolean {
  return provider === 'email';
}

export function needsSignName(provider: string): boolean {
  return provider === 'aliyun' || provider === 'tencentcloud';
}

export function needsSdkAppId(provider: string): boolean {
  return provider === 'tencentcloud';
}

export function buildSmsProviderRequest(
  form: SmsSettingsForm,
  translate: (key: string) => string
): SmsProvider {
  const providerName = form.providerName.trim();
  if (!providerName) {
    throw new Error(translate('smsSettings.form.providerNameRequired'));
  }

  const request: SmsProvider = {
    provider: form.provider,
    providerName,
    status: Number(form.status),
    message: form.message.trim() || undefined,
    description: form.description.trim() || undefined
  };

  if (isEmailProvider(form.provider)) {
    return request;
  }

  const appKey = form.appKey.trim();
  if (!appKey) {
    throw new Error(translate('smsSettings.form.appKeyRequired'));
  }
  const appSecret = form.appSecret.trim();
  if (!appSecret) {
    throw new Error(translate('smsSettings.form.appSecretRequired'));
  }
  const templateId = form.templateId.trim();
  if (!templateId) {
    throw new Error(translate('smsSettings.form.templateIdRequired'));
  }
  if (needsSdkAppId(form.provider) && !form.smsSdkAppId.trim()) {
    throw new Error(translate('smsSettings.form.smsSdkAppIdRequired'));
  }
  if (needsSignName(form.provider) && !form.signName.trim()) {
    throw new Error(translate('smsSettings.form.signNameRequired'));
  }

  return {
    ...request,
    appKey,
    appSecret,
    templateId,
    signName: form.signName.trim() || undefined,
    smsSdkAppId: form.smsSdkAppId.trim() || undefined
  };
}
