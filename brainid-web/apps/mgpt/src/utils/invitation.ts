const DEFAULT_OAUTH_ORIGIN = 'http://localhost:4200';

export function buildInvitationUrl(token: string): string {
  const configured = (import.meta.env.VITE_OAUTH_LOGIN_URL ?? '').trim();
  let origin = DEFAULT_OAUTH_ORIGIN;
  if (configured) {
    try {
      origin = new URL(configured).origin;
    } catch {
      origin = DEFAULT_OAUTH_ORIGIN;
    }
  }
  return `${origin}/invitation?token=${encodeURIComponent(token)}`;
}
