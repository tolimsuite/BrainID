import { apiDelete, apiGet, apiPost, toPage, unwrapPayload, type ApiPage } from './http';

export interface SigningKey {
  id: string;
  name: string;
  purpose: string;
  algorithm: string;
  publicKey?: string;
  fingerprint?: string;
  status: string;
  createdBy?: string;
  createdDate?: string;
  activatedDate?: string;
  retiredDate?: string;
}

export interface JwksKey {
  kty?: string;
  use?: string;
  kid?: string;
  alg?: string;
  crv?: string;
  n?: string;
  e?: string;
  x?: string;
  y?: string;
  fingerprint?: string;
}

export interface Jwks {
  keys: JwksKey[];
}

export interface GenerateKeyRequest {
  name: string;
  purpose: string;
  algorithm: string;
}

export interface RotateKeyRequest {
  purpose: string;
  algorithm?: string;
  name?: string;
}

export async function fetchSigningKeys(page = 1, size = 20): Promise<ApiPage<SigningKey>> {
  return toPage<SigningKey>(await apiGet<unknown>('/signing-keys', { page, size }));
}

export async function generateSigningKey(request: GenerateKeyRequest): Promise<SigningKey> {
  return unwrapPayload<SigningKey>(await apiPost<unknown>('/signing-keys', request));
}

export async function activateSigningKey(id: string): Promise<SigningKey> {
  return unwrapPayload<SigningKey>(
    await apiPost<unknown>(`/signing-keys/${encodeURIComponent(id)}/activate`)
  );
}

export async function retireSigningKey(id: string): Promise<SigningKey> {
  return unwrapPayload<SigningKey>(
    await apiPost<unknown>(`/signing-keys/${encodeURIComponent(id)}/retire`)
  );
}

export async function rotateSigningKey(request: RotateKeyRequest): Promise<SigningKey> {
  return unwrapPayload<SigningKey>(await apiPost<unknown>('/signing-keys/rotate', request));
}

export async function deleteSigningKey(id: string): Promise<void> {
  await apiDelete<unknown>(`/signing-keys/${encodeURIComponent(id)}`);
}

export async function fetchJwks(purpose: string): Promise<Jwks> {
  return unwrapPayload<Jwks>(await apiGet<unknown>('/signing-keys/jwks', { purpose }));
}
