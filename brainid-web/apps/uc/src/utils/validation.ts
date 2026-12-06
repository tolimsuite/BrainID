const SCOPE_PATTERN = /^[A-Za-z0-9._:/-]{1,64}$/;
const MAX_SCOPES = 20;
const MAX_PROTECTED_APPS = 100;
const MAX_APP_ID_LENGTH = 45;

export type ParseFailure = 'tooManyScopes' | 'invalidScope' | 'tooManyApps' | 'invalidApp';
export type ParseResult<T> = { ok: true; value: T } | { ok: false; error: ParseFailure };

function uniqueParts(value: string): string[] {
  const parts = value
    .split(/[\s,]+/)
    .map((part) => part.trim())
    .filter(Boolean);
  return Array.from(new Set(parts));
}

export function parseTokenScopes(value: string): ParseResult<string[]> {
  const scopes = uniqueParts(value);
  if (scopes.length > MAX_SCOPES) {
    return { ok: false, error: 'tooManyScopes' };
  }
  if (scopes.some((scope) => !SCOPE_PATTERN.test(scope))) {
    return { ok: false, error: 'invalidScope' };
  }
  return { ok: true, value: scopes };
}

export function parseProtectedApps(value: string): ParseResult<string[]> {
  const apps = uniqueParts(value);
  if (apps.length > MAX_PROTECTED_APPS) {
    return { ok: false, error: 'tooManyApps' };
  }
  if (apps.some((app) => app.length > MAX_APP_ID_LENGTH)) {
    return { ok: false, error: 'invalidApp' };
  }
  return { ok: true, value: apps };
}

export type ExpiryParseResult = { ok: true; value: number | undefined } | { ok: false };

export function parseExpiresInDays(value: string): ExpiryParseResult {
  const trimmed = value.trim();
  if (!trimmed) {
    return { ok: true, value: undefined };
  }
  const days = Number(trimmed);
  if (!Number.isInteger(days) || days < 1) {
    return { ok: false };
  }
  return { ok: true, value: days };
}

export type AppPasswordFailure = 'required' | 'tooShort' | 'tooLong' | 'mismatch';

export function validateAppPasswordForm(
  oldPassword: string,
  newPassword: string,
  confirmPassword: string
): AppPasswordFailure | null {
  if (!oldPassword.trim() || !newPassword.trim() || !confirmPassword.trim()) {
    return 'required';
  }
  if (newPassword.length < 6) {
    return 'tooShort';
  }
  if (newPassword.length > 128) {
    return 'tooLong';
  }
  if (newPassword !== confirmPassword) {
    return 'mismatch';
  }
  return null;
}
