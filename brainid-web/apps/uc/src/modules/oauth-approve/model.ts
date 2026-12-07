const SCOPE_DESCRIPTION_KEYS: Record<string, string> = {
  openid: 'approval.scopeOpenid',
  profile: 'approval.scopeProfile',
  email: 'approval.scopeEmail'
};

export function scopeLabel(scope: string, t: (key: string) => string): string {
  const key = SCOPE_DESCRIPTION_KEYS[scope];
  return key ? t(key) : scope;
}
