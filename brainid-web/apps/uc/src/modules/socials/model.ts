const PROVIDER_KEYS: Record<string, string> = {
  wecom: 'socials.providerWecom',
  feishu: 'socials.providerFeishu',
  dingtalk: 'socials.providerDingtalk',
  wechatopen: 'socials.providerWechatopen'
};

export type UnbindTarget = { id: string; provider: string; account: string };

export function providerLabel(provider: string | undefined, t: (key: string) => string): string {
  if (!provider) {
    return '—';
  }
  const key = PROVIDER_KEYS[provider];
  return key ? t(key) : provider;
}
