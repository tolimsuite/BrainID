import {
  apiDelete,
  apiGet,
  apiPost,
  apiPut,
  createCrudService,
  toPage,
  unwrapPayload,
  type ApiPage
} from './http';

export interface ApplicationSummary {
  id: string;
  appName: string;
  protocol?: string;
  status?: number;
  description?: string;
  loginUrl?: string;
}

export interface ApplicationDetail {
  id: string;
  appName?: string;
  protocol?: string;
  [key: string]: unknown;
}

export interface OAuthClientKey {
  id: string;
  kid: string;
  alg: string;
  status: string;
  createdDate?: string;
  modifiedDate?: string;
}

export interface OAuthClientKeyValues {
  kid?: string;
  alg?: string;
  publicKey?: string;
}

export interface ApplicationBranding {
  appId: string;
  instId?: string;
  displayName?: string;
  logoUrl?: string;
  backgroundColor?: string;
  primaryColor?: string;
  footerText?: string;
  customCss?: string;
  updatedBy?: string;
  updatedDate?: string;
}

export interface ApplicationBrandingValues {
  displayName?: string;
  logoUrl?: string;
  backgroundColor?: string;
  primaryColor?: string;
  footerText?: string;
  customCss?: string;
}

export interface ActionHook {
  id: string;
  appId?: string;
  name: string;
  hookType: string;
  expression?: string;
  endpoint?: string;
  hasSecret?: boolean;
  enabled: boolean;
  sortIndex?: number;
  createdBy?: string;
  createdDate?: string;
}

export interface ActionHookValues {
  appId?: string;
  name?: string;
  hookType?: string;
  expression?: string;
  endpoint?: string;
  secret?: string;
  enabled?: boolean;
  sortIndex?: number;
}

export interface Adapter {
  id: string;
  name: string;
  protocol?: string;
  adapter?: string;
  description?: string;
  sortIndex?: number;
  createdBy?: string;
  createdDate?: string;
}

export interface AdapterValues {
  id?: string;
  name?: string;
  protocol?: string;
  adapter?: string;
  description?: string;
  sortIndex?: number;
}

export const APP_PROTOCOLS = [
  { key: 'jwt', path: '/apps/jwt' },
  { key: 'cas', path: '/apps/cas' },
  { key: 'oauth20', path: '/apps/oauth20' },
  { key: 'saml20', path: '/apps/saml20' },
  { key: 'formbased', path: '/apps/formbased' },
  { key: 'tokenbased', path: '/apps/tokenbased' },
  { key: 'extendedapi', path: '/apps/extendedapi' }
] as const;

export type ApplicationProtocolKey = (typeof APP_PROTOCOLS)[number]['key'];

function protocolPath(protocol: ApplicationProtocolKey): string {
  return APP_PROTOCOLS.find((entry) => entry.key === protocol)?.path ?? '/apps/jwt';
}

export async function fetchApplicationOptions(): Promise<ApplicationSummary[]> {
  const payload = await apiGet<unknown>('/apps/fetch', { page: 1, size: 100 });
  return toPage<ApplicationSummary>(payload, 100).rows;
}

export async function fetchApplicationDetail(id: string): Promise<ApplicationDetail> {
  return unwrapPayload<ApplicationDetail>(
    await apiGet<unknown>(`/apps/get/${encodeURIComponent(id)}`)
  );
}

export async function fetchProtocolTemplate(
  protocol: ApplicationProtocolKey
): Promise<ApplicationDetail> {
  return unwrapPayload<ApplicationDetail>(await apiGet<unknown>(`${protocolPath(protocol)}/init`));
}

export async function fetchProtocolDetail(
  protocol: ApplicationProtocolKey,
  id: string
): Promise<ApplicationDetail> {
  return unwrapPayload<ApplicationDetail>(
    await apiGet<unknown>(`${protocolPath(protocol)}/get/${encodeURIComponent(id)}`)
  );
}

export async function createProtocolApplication(
  protocol: ApplicationProtocolKey,
  detail: ApplicationDetail
): Promise<ApplicationDetail> {
  return unwrapPayload<ApplicationDetail>(
    await apiPost<unknown>(`${protocolPath(protocol)}/add`, detail)
  );
}

export async function updateProtocolApplication(
  protocol: ApplicationProtocolKey,
  detail: ApplicationDetail
): Promise<ApplicationDetail> {
  return unwrapPayload<ApplicationDetail>(
    await apiPut<unknown>(`${protocolPath(protocol)}/update`, detail)
  );
}

export async function deleteProtocolApplication(
  protocol: ApplicationProtocolKey,
  ids: string[]
): Promise<void> {
  await apiDelete<unknown>(`${protocolPath(protocol)}/delete`, { ids });
}

export async function updateApplicationExtendAttributes(
  detail: ApplicationDetail
): Promise<ApplicationDetail> {
  return unwrapPayload<ApplicationDetail>(await apiPost<unknown>('/apps/updateExtendAttr', detail));
}

export async function generateApplicationSecret(type: string, id?: string): Promise<string> {
  return unwrapPayload<string>(
    await apiPost<unknown>(`/apps/generate/secret/${encodeURIComponent(type)}`, undefined, { id })
  );
}

export async function fetchClientKeys(
  appId: string,
  page = 1,
  size = 50
): Promise<ApiPage<OAuthClientKey>> {
  return toPage<OAuthClientKey>(
    await apiGet<unknown>(`/applications/${encodeURIComponent(appId)}/keys`, { page, size })
  );
}

export async function createClientKey(
  appId: string,
  request: OAuthClientKeyValues
): Promise<OAuthClientKey> {
  return unwrapPayload<OAuthClientKey>(
    await apiPost<unknown>(`/applications/${encodeURIComponent(appId)}/keys`, request)
  );
}

export async function disableClientKey(appId: string, keyId: string): Promise<OAuthClientKey> {
  return unwrapPayload<OAuthClientKey>(
    await apiPost<unknown>(
      `/applications/${encodeURIComponent(appId)}/keys/${encodeURIComponent(keyId)}/disable`
    )
  );
}

export async function deleteClientKey(appId: string, keyId: string): Promise<void> {
  await apiDelete<unknown>(
    `/applications/${encodeURIComponent(appId)}/keys/${encodeURIComponent(keyId)}`
  );
}

export async function fetchApplicationBranding(appId: string): Promise<ApplicationBranding> {
  return (
    unwrapPayload<ApplicationBranding>(
      await apiGet<unknown>(`/applications/${encodeURIComponent(appId)}/login-branding`)
    ) ?? { appId }
  );
}

export async function saveApplicationBranding(
  appId: string,
  request: ApplicationBrandingValues
): Promise<ApplicationBranding> {
  return unwrapPayload<ApplicationBranding>(
    await apiPut<unknown>(`/applications/${encodeURIComponent(appId)}/login-branding`, request)
  );
}

export const actionHooks = createCrudService<ActionHook, ActionHookValues>('/config/actions', {
  idPath: (id) => `/config/actions/${encodeURIComponent(id)}`
});

export async function fetchAdapters(page = 1, size = 50): Promise<ApiPage<Adapter>> {
  return toPage<Adapter>(await apiGet<unknown>('/config/adapters/fetch', { page, size }));
}

export async function createAdapter(request: AdapterValues): Promise<Adapter> {
  return unwrapPayload<Adapter>(await apiPost<unknown>('/config/adapters/add', request));
}

export async function updateAdapter(request: AdapterValues): Promise<Adapter> {
  return unwrapPayload<Adapter>(await apiPut<unknown>('/config/adapters/update', request));
}

export async function deleteAdapters(ids: string[]): Promise<void> {
  await apiDelete<unknown>('/config/adapters/delete', { ids });
}
