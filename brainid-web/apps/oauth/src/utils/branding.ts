export type LoginBranding = {
  displayName?: string;
  logoUrl?: string;
  backgroundColor?: string;
  primaryColor?: string;
  footerText?: string;
  customCss?: string;
};

const LOGIN_BRANDING_PATH = '/apis/brainid.tolim.cn/v1alpha1/sign/branding';
const HEX_COLOR = /^#(?:[0-9a-f]{3}|[0-9a-f]{6})$/i;
const REMOTE_OR_DATA_IMAGE = /^(?:https?:\/\/|data:image\/)/i;
const MAX_CUSTOM_CSS_LENGTH = 20000;
const UNSAFE_CUSTOM_CSS = [
  /@import/i,
  /url\s*\(/i,
  /expression\s*\(/i,
  /javascript\s*:/i,
  /behavior\s*:/i,
  /-moz-binding/i,
  /<\s*\/\s*style/i,
  /<script/i
];

export function loginBrandingPath(appId: string): string {
  return `${LOGIN_BRANDING_PATH}/${encodeURIComponent(appId)}`;
}

function textValue(value: unknown, maxLength: number): string | undefined {
  if (typeof value !== 'string') {
    return undefined;
  }
  const trimmed = value.trim();
  return trimmed ? trimmed.slice(0, maxLength) : undefined;
}

function hexColor(value: unknown): string | undefined {
  const trimmed = textValue(value, 32);
  return trimmed && HEX_COLOR.test(trimmed) ? trimmed : undefined;
}

function logoUrl(value: unknown): string | undefined {
  const trimmed = textValue(value, 500);
  return trimmed && REMOTE_OR_DATA_IMAGE.test(trimmed) ? trimmed : undefined;
}

export function sanitizeCustomCss(value: unknown): string | undefined {
  if (typeof value !== 'string' || value.length > MAX_CUSTOM_CSS_LENGTH) {
    return undefined;
  }
  const trimmed = value.trim();
  if (!trimmed) {
    return undefined;
  }
  return UNSAFE_CUSTOM_CSS.some((pattern) => pattern.test(trimmed)) ? undefined : trimmed;
}

export function parseLoginBranding(payload: unknown): LoginBranding | null {
  if (!payload || typeof payload !== 'object') {
    return null;
  }
  const envelope = payload as { code?: unknown; data?: unknown };
  if (envelope.code !== 0 || !envelope.data || typeof envelope.data !== 'object') {
    return null;
  }
  const data = envelope.data as Record<string, unknown>;
  const branding: LoginBranding = {
    displayName: textValue(data.displayName, 100),
    logoUrl: logoUrl(data.logoUrl),
    backgroundColor: hexColor(data.backgroundColor),
    primaryColor: hexColor(data.primaryColor),
    footerText: textValue(data.footerText, 200),
    customCss: sanitizeCustomCss(data.customCss)
  };
  return Object.values(branding).some((value) => value !== undefined) ? branding : null;
}

export async function loadLoginBranding(appId: string): Promise<LoginBranding | null> {
  try {
    const response = await fetch(loginBrandingPath(appId), {
      headers: { Accept: 'application/json' }
    });
    if (!response.ok) {
      return null;
    }
    return parseLoginBranding(await response.json());
  } catch {
    return null;
  }
}
