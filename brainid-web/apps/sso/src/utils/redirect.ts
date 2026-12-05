import { isAllowedRedirectUri, type BrainIdCongressAudience } from '@brainid/authentication';

import { portalOrigin } from './portal';

export type LoginRedirectResolution =
  | { status: 'missing' }
  | { status: 'untrusted'; candidate: string }
  | { status: 'ok'; target: string };

export function hasLoginRedirect(search: string): boolean {
  const params = new URLSearchParams(search);
  const candidate = params.get('redirect_uri') ?? params.get('redirect');
  return Boolean(candidate?.trim());
}

export function resolveCongressAudience(
  search: string,
  hasRedirect: boolean
): BrainIdCongressAudience {
  const requested = new URLSearchParams(search).get('audience');
  if (requested === 'PORTAL') {
    return 'PORTAL';
  }
  if (requested === 'MANAGEMENT') {
    return 'MANAGEMENT';
  }
  return hasRedirect ? 'MANAGEMENT' : 'PORTAL';
}

export function resolveLoginRedirect(
  search: string,
  origin: string,
  allowedOrigins: readonly string[]
): LoginRedirectResolution {
  const params = new URLSearchParams(search);
  const candidate = params.get('redirect_uri') ?? params.get('redirect');
  if (!candidate) {
    return { status: 'missing' };
  }
  if (!isAllowedRedirectUri(candidate, allowedOrigins, origin)) {
    return { status: 'untrusted', candidate };
  }
  return { status: 'ok', target: new URL(candidate, origin).toString() };
}

function normalizeOrigin(value: string): string | null {
  try {
    const url = new URL(value);
    return url.protocol === 'http:' || url.protocol === 'https:' ? url.origin : null;
  } catch {
    return null;
  }
}

export function allowedRedirectOrigins(): string[] {
  const configured = (import.meta.env.VITE_ALLOWED_REDIRECT_ORIGINS ?? '')
    .split(',')
    .map((origin) => normalizeOrigin(origin.trim()))
    .filter((origin): origin is string => origin !== null);
  const origins = new Set(configured);
  const portal = portalOrigin();
  if (portal) {
    origins.add(portal);
  }
  if (import.meta.env.DEV) {
    origins.add('http://localhost:4200');
    origins.add('http://localhost:4201');
  }
  return [...origins];
}
