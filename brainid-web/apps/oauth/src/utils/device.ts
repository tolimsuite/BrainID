const USER_CODE_LENGTH = 8;

export function normalizeUserCode(value: string): string {
  return value
    .toUpperCase()
    .replace(/[^A-Z0-9]/g, '')
    .slice(0, USER_CODE_LENGTH);
}

export function isCompleteUserCode(value: string): boolean {
  return normalizeUserCode(value).length === USER_CODE_LENGTH;
}

export function formatUserCode(value: string): string {
  const code = normalizeUserCode(value);
  return code.length > 4 ? `${code.slice(0, 4)} ${code.slice(4)}` : code;
}

export function readDeviceUserCode(search: string): string {
  return normalizeUserCode(new URLSearchParams(search).get('user_code') ?? '');
}

export function deviceApprovalUrl(origin: string, userCode: string): string {
  const params = new URLSearchParams({ user_code: normalizeUserCode(userCode) });
  return `${origin}/device?${params.toString()}`;
}
