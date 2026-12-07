import {
  apiGet,
  apiPost,
  apiPut,
  createCrudService,
  toPage,
  unwrapPayload,
  type ApiPage
} from './http';

export interface UpstreamOidcIdp {
  id: string;
  name: string;
  issuer: string;
  clientId: string;
  scopes?: string;
  authorizationEndpoint?: string;
  tokenEndpoint?: string;
  userinfoEndpoint?: string;
  jwksUri?: string;
  attributeMapping?: string;
  jitEnabled: boolean;
  status: number;
  createdBy?: string;
  createdDate?: string;
}

export interface UpstreamOidcValues {
  name?: string;
  issuer?: string;
  clientId?: string;
  clientSecret?: string;
  scopes?: string;
  authorizationEndpoint?: string;
  tokenEndpoint?: string;
  userinfoEndpoint?: string;
  jwksUri?: string;
  attributeMapping?: string;
  jitEnabled?: boolean;
  status?: number;
}

export interface UpstreamSamlIdp {
  id: string;
  name: string;
  entityId: string;
  oauthUrl: string;
  sloUrl?: string;
  signingCert: string;
  nameIdFormat: string;
  attributeMapping?: {
    username?: string;
    email?: string;
    displayName?: string;
  };
  jitEnabled: number;
  status: number;
  createdBy?: string;
  createdDate?: string;
}

export interface UpstreamSamlValues {
  name?: string;
  entityId?: string;
  oauthUrl?: string;
  sloUrl?: string;
  signingCert?: string;
  nameIdFormat?: string;
  attributeMapping?: {
    username?: string;
    email?: string;
    displayName?: string;
  };
  jitEnabled?: number;
  status?: number;
}

export interface ScimConnection {
  id: string;
  name: string;
  endpoint: string;
  authMode: string;
  token?: string;
  username?: string;
  password?: string;
  enabled: boolean;
  lastRun?: string;
  status?: string;
  createdBy?: string;
  createdDate?: string;
}

export interface ScimConnectionValues {
  name?: string;
  endpoint?: string;
  authMode?: string;
  token?: string;
  username?: string;
  password?: string;
  enabled?: boolean;
}

export interface ScimTestResult {
  reachable: boolean;
  statusCode: number;
  message?: string;
}

export interface ScimRunRow {
  resource: string;
  status: string;
  created: number;
  updated: number;
  skipped: number;
  failed: number;
  message?: string;
}

export interface ScimLog {
  id: string;
  resource: string;
  status: string;
  created: number;
  updated: number;
  skipped: number;
  failed: number;
  message?: string;
  createdDate?: string;
}

export interface IdentityProviderConfig {
  id: string;
  type: string;
  endpoint: string;
  apiKeyConfigured: boolean;
  timeoutSeconds: number;
  status: number;
  createdDate?: string;
  modifiedDate?: string;
}

export interface IdentityProviderValues {
  endpoint?: string;
  apiKey?: string;
  timeoutSeconds?: number;
  status?: number;
}

export const upstreamOidcIdps = createCrudService<UpstreamOidcIdp, UpstreamOidcValues>(
  '/upstream-idps/oidc'
);
export const upstreamSamlIdps = createCrudService<UpstreamSamlIdp, UpstreamSamlValues>(
  '/upstream-idps/saml'
);
export const scimConnections = createCrudService<ScimConnection, ScimConnectionValues>(
  '/config/scim-connections'
);

export async function discoverOidc(issuer: string): Promise<{
  authorizationEndpoint?: string;
  tokenEndpoint?: string;
  userinfoEndpoint?: string;
  jwksUri?: string;
}> {
  return unwrapPayload<{
    authorizationEndpoint?: string;
    tokenEndpoint?: string;
    userinfoEndpoint?: string;
    jwksUri?: string;
  }>(await apiPost<unknown>('/upstream-idps/oidc/discovery', { issuer }));
}

export async function testScimConnection(id: string): Promise<ScimTestResult> {
  return unwrapPayload<ScimTestResult>(
    await apiPost<unknown>(`/config/scim-connections/${encodeURIComponent(id)}/test`)
  );
}

export async function runScimConnection(
  id: string,
  resource: string
): Promise<{ runs: ScimRunRow[] }> {
  return unwrapPayload<{ runs: ScimRunRow[] }>(
    await apiPost<unknown>(`/config/scim-connections/${encodeURIComponent(id)}/run`, undefined, {
      resource
    })
  );
}

export async function fetchScimLogs(id: string, page = 1, size = 20): Promise<ApiPage<ScimLog>> {
  return toPage<ScimLog>(
    await apiGet<unknown>(`/config/scim-connections/${encodeURIComponent(id)}/logs`, {
      page,
      size
    })
  );
}

export async function fetchIdentityProviders(
  page = 1,
  size = 20
): Promise<ApiPage<IdentityProviderConfig>> {
  return toPage<IdentityProviderConfig>(
    await apiGet<unknown>('/identity-providers', { page, size })
  );
}

export async function saveIdentityProvider(
  type: string,
  values: IdentityProviderValues
): Promise<IdentityProviderConfig> {
  return unwrapPayload<IdentityProviderConfig>(
    await apiPut<unknown>(`/identity-providers/${encodeURIComponent(type)}`, values)
  );
}
