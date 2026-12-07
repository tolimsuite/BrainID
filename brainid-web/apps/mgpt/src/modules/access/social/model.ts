import type { SocialProvider } from '@brainid/api-client';

export const PAGE_SIZES = [10, 20, 50];
export const STATUS_ACTIVE = 1;
export const STATUS_DISABLED = 0;
export const STATUS_ALL = 'all';
export const PROVIDER_ALL = 'all';

export const PROVIDER_OPTIONS: ReadonlyArray<{ value: string; labelKey: string }> = [
  { value: 'wecom', labelKey: 'socialServices.providers.wecom' },
  { value: 'feishu', labelKey: 'socialServices.providers.feishu' },
  { value: 'dingtalk', labelKey: 'socialServices.providers.dingtalk' },
  { value: 'wechatopen', labelKey: 'socialServices.providers.wechatOpen' }
];

export type Translate = (key: string) => string;

export type SelectOption = { value: string; label: string };

export type FormState = {
  id?: string;
  provider: string;
  providerName: string;
  icon: string;
  clientId: string;
  clientSecret: string;
  agentId: string;
  display: boolean;
  scanCode: boolean;
  sortIndex: string;
  status: string;
};

export function emptyForm(): FormState {
  return {
    provider: 'wecom',
    providerName: '',
    icon: '',
    clientId: '',
    clientSecret: '',
    agentId: '',
    display: true,
    scanCode: false,
    sortIndex: '1',
    status: String(STATUS_ACTIVE)
  };
}

export function toForm(provider: SocialProvider): FormState {
  return {
    id: provider.id,
    provider: provider.provider ?? 'wecom',
    providerName: provider.providerName ?? '',
    icon: provider.icon ?? '',
    clientId: provider.clientId ?? '',
    clientSecret: provider.clientSecret ?? '',
    agentId: provider.agentId ?? '',
    display: provider.display === 'true',
    scanCode: provider.scanCode === 'true',
    sortIndex: String(provider.sortIndex ?? 1),
    status: String(provider.status === STATUS_DISABLED ? STATUS_DISABLED : STATUS_ACTIVE)
  };
}

export function socialProviderLabel(value: string | undefined, translate: Translate): string {
  if (!value) {
    return '—';
  }
  const option = PROVIDER_OPTIONS.find((item) => item.value === value);
  return option ? translate(option.labelKey) : value;
}

export function socialProviderFormItems(provider: string, translate: Translate): SelectOption[] {
  const items = PROVIDER_OPTIONS.map((item) => ({
    value: item.value,
    label: translate(item.labelKey)
  }));
  if (provider && !items.some((item) => item.value === provider)) {
    items.push({ value: provider, label: provider });
  }
  return items;
}

export function buildProviderPayload(
  form: FormState,
  isEditing: boolean,
  translate: Translate
): SocialProvider {
  const providerName = form.providerName.trim();
  if (!providerName) {
    throw new Error(translate('socialServices.form.providerNameRequired'));
  }
  const clientId = form.clientId.trim();
  if (!clientId) {
    throw new Error(translate('socialServices.form.clientIdRequired'));
  }
  const clientSecret = form.clientSecret.trim();
  if (!isEditing && !clientSecret) {
    throw new Error(translate('socialServices.form.clientSecretRequired'));
  }
  const sortIndex = Number(form.sortIndex);

  return {
    id: form.id,
    provider: form.provider,
    providerName,
    icon: form.icon.trim() || undefined,
    clientId,
    clientSecret: clientSecret || undefined,
    agentId: form.agentId.trim() || undefined,
    display: form.display ? 'true' : 'false',
    scanCode: form.scanCode ? 'true' : 'false',
    sortIndex: Number.isFinite(sortIndex) ? sortIndex : 1,
    status: Number(form.status)
  };
}
