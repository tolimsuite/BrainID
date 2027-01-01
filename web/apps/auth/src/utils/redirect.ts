const REDIRECT_PROBE_ORIGIN = 'https://brainid.invalid';
const CONTROL_CHARACTERS = /[\u0000-\u001f\u007f]/;

export function resolveSafeRedirect(redirect: string | null | undefined): string | undefined {
  if (
    !redirect ||
    !redirect.startsWith('/') ||
    redirect.startsWith('//') ||
    redirect.includes('\\') ||
    CONTROL_CHARACTERS.test(redirect)
  ) {
    return undefined;
  }
  try {
    const parsed = new URL(redirect, REDIRECT_PROBE_ORIGIN);
    if (parsed.origin !== REDIRECT_PROBE_ORIGIN || parsed.pathname.startsWith('//')) {
      return undefined;
    }
    return `${parsed.pathname}${parsed.search}${parsed.hash}`;
  } catch {
    return undefined;
  }
}

export function resolveRedirectQuery(search: string): string | undefined {
  return resolveSafeRedirect(new URLSearchParams(search).get('redirect'));
}
