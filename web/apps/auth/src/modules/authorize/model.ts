export interface AuthorizeApiEnvelope<T> {
  success: boolean;
  status?: string;
  message?: string;
  result?: T;
}

export interface AuthorizeUser {
  id: string;
  username: string;
  fullName?: string | null;
  nickName?: string | null;
  avatar?: string | null;
}

export interface AuthorizeInfo {
  token: string;
  appCode: string;
  appName: string;
  appIcon?: string | null;
  protocol: string;
  user: AuthorizeUser;
  scopes?: string[] | null;
}

export interface AuthorizeProtocolFormField {
  name: string;
  value: string;
}

export interface AuthorizeProtocolForm {
  action: string;
  method: string;
  fields: AuthorizeProtocolFormField[];
}

export interface AuthorizeApproveResult {
  token: string;
  decision: 'approved';
  redirectUrl?: string;
  form?: AuthorizeProtocolForm;
}

export interface AuthorizeDenyResult {
  token: string;
  decision: 'denied';
  errorRedirectUrl?: string;
}

export interface AuthorizeSwitchAccountResult {
  loginUrl: string;
}

export interface AuthorizeFailure {
  status?: number;
  message?: string;
}

const SCOPE_TRANSLATION_KEYS: Readonly<Record<string, string>> = {
  openid: 'pages.authorize.scope.openid',
  profile: 'pages.authorize.scope.profile',
  email: 'pages.authorize.scope.email',
  phone: 'pages.authorize.scope.phone',
  address: 'pages.authorize.scope.address',
  offline_access: 'pages.authorize.scope.offline_access'
};

export function resolveAuthorizeToken(search: string): string | undefined {
  const token = new URLSearchParams(search).get('token');
  return token?.trim() ? token : undefined;
}

export function authorizeDisplayName(user: AuthorizeUser): string {
  return user.fullName?.trim() || user.nickName?.trim() || user.username.trim();
}

export function uniqueScopes(scopes: readonly string[] | null | undefined): string[] {
  if (!scopes) {
    return [];
  }
  const seen = new Set<string>();
  const result: string[] = [];
  for (const scope of scopes) {
    const normalized = scope.trim();
    if (normalized && !seen.has(normalized)) {
      seen.add(normalized);
      result.push(normalized);
    }
  }
  return result;
}

export function scopeTranslationKey(scope: string): string | undefined {
  return SCOPE_TRANSLATION_KEYS[scope];
}

export function authorizePath(token: string): string {
  return `/authorize?token=${encodeURIComponent(token)}`;
}

export function buildAuthorizeLoginRedirect(token: string): string {
  return `/login?redirect=${encodeURIComponent(authorizePath(token))}`;
}

export function readAuthorizeFailure(reason: unknown): AuthorizeFailure {
  if (typeof reason !== 'object' || reason === null || !('response' in reason)) {
    return {};
  }
  const response = (reason as { response?: unknown }).response;
  if (typeof response !== 'object' || response === null) {
    return {};
  }
  const rawStatus = (response as { status?: unknown }).status;
  const status = typeof rawStatus === 'number' ? rawStatus : undefined;
  const data = (response as { data?: unknown }).data;
  let message: string | undefined;
  if (typeof data === 'object' && data !== null && 'message' in data) {
    const rawMessage = (data as { message?: unknown }).message;
    if (typeof rawMessage === 'string' && rawMessage) {
      message = rawMessage;
    }
  }
  return { status, message };
}

export function submitProtocolForm(form: AuthorizeProtocolForm, doc: Document = document): void {
  const element = doc.createElement('form');
  element.method = form.method || 'POST';
  element.action = form.action;
  element.style.display = 'none';
  element.setAttribute('enctype', 'application/x-www-form-urlencoded');
  for (const field of form.fields) {
    const input = doc.createElement('input');
    input.type = 'hidden';
    input.name = field.name;
    input.value = field.value;
    element.appendChild(input);
  }
  doc.body.appendChild(element);
  try {
    element.submit();
  } finally {
    element.remove();
  }
}
