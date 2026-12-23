const BLOCKED_REDIRECT_TARGETS = new Set(['null', 'undefined']);

export function sanitizeRedirectPath(target?: string | null): string | undefined {
  if (!target) {
    return undefined;
  }
  const value = target.trim();
  if (!value || BLOCKED_REDIRECT_TARGETS.has(value.toLowerCase())) {
    return undefined;
  }
  if (!value.startsWith('/') || value.startsWith('//')) {
    return undefined;
  }
  if (/[\u0000-\u001f\\]/.test(value)) {
    return undefined;
  }
  return value;
}
