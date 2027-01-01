export interface PopupMessageEventLike {
  origin: string;
  source: unknown;
  data: unknown;
}

function isHttpUrl(value: URL): boolean {
  return value.protocol === 'http:' || value.protocol === 'https:';
}

export function resolvePopupOrigin(url: string, baseHref?: string): string | undefined {
  if (!url) {
    return undefined;
  }
  const base = baseHref ?? (typeof window !== 'undefined' ? window.location.href : undefined);
  try {
    const parsed = base ? new URL(url, base) : new URL(url);
    return isHttpUrl(parsed) ? parsed.origin : undefined;
  } catch {
    return undefined;
  }
}

export function isTrustedPopupMessage(
  event: PopupMessageEventLike,
  popup: Window | null,
  expectedOrigin: string | undefined
): boolean {
  if (!popup || !expectedOrigin) {
    return false;
  }
  if (event.source !== popup) {
    return false;
  }
  return event.origin === expectedOrigin;
}

export function postPopupMessage(
  target: Window | null | undefined,
  message: string,
  targetOrigin: string | undefined
): boolean {
  if (!target || !targetOrigin) {
    return false;
  }
  let parsed: URL;
  try {
    parsed = new URL(targetOrigin);
  } catch {
    return false;
  }
  if (!isHttpUrl(parsed) || parsed.origin !== targetOrigin) {
    return false;
  }
  target.postMessage(message, parsed.origin);
  return true;
}
