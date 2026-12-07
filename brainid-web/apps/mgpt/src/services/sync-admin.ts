import { apiDelete, apiGet, apiPost, apiPut, toPage, unwrapPayload } from './http';

export interface SynchronizerOption {
  id: string;
  name: string;
  sourceType?: string;
  status?: string;
}

export interface SyncMapping {
  id?: number;
  syncId?: number;
  name?: string;
  objectType?: string;
  targetField?: string;
  targetFieldName?: string;
  sourceField?: string;
  sourceFieldName?: string;
  description?: string;
}

export interface SyncCheckpoint {
  id: string;
  resource: string;
  lastValue?: string;
  updateDate?: string;
}

export interface WebhookTokenState {
  synchronizerId: string;
  configured: boolean;
  tokenMask?: string;
}

export interface CdcStatus {
  enabled: boolean;
  received: number;
  batches: number;
  pushes: number;
  failures: number;
  disconnects: number;
  lastEventAt?: string;
}

export async function fetchSynchronizerOptions(): Promise<SynchronizerOption[]> {
  const payload = await apiGet<unknown>('/config/synchronizers/fetch', {
    page: 1,
    size: 100
  });
  return toPage<SynchronizerOption>(payload, 100).rows;
}

export async function fetchMappings(syncId: string): Promise<SyncMapping[]> {
  return (
    unwrapPayload<SyncMapping[]>(
      await apiGet<unknown>(`/config/synchronizers/mapping-list/${encodeURIComponent(syncId)}`)
    ) ?? []
  );
}

export async function createMapping(request: SyncMapping): Promise<void> {
  await apiPost<unknown>('/config/synchronizers/mapping-add', request);
}

export async function updateMapping(request: SyncMapping): Promise<void> {
  await apiPut<unknown>('/config/synchronizers/mapping-update', request);
}

export async function deleteMapping(id: number): Promise<void> {
  await apiDelete<unknown>(`/config/synchronizers/mapping-delete/${id}`);
}

export async function fetchCheckpoints(syncId: string): Promise<SyncCheckpoint[]> {
  const payload = unwrapPayload<{ checkpoints: SyncCheckpoint[] }>(
    await apiGet<unknown>(`/config/synchronizers/${encodeURIComponent(syncId)}/checkpoints`)
  );
  return payload?.checkpoints ?? [];
}

export async function deleteCheckpoint(syncId: string, resource: string): Promise<void> {
  await apiDelete<unknown>(
    `/config/synchronizers/${encodeURIComponent(syncId)}/checkpoints/${encodeURIComponent(resource)}`
  );
}

export async function fetchWebhookTokenState(syncId: string): Promise<WebhookTokenState> {
  return unwrapPayload<WebhookTokenState>(
    await apiGet<unknown>(`/config/synchronizers/${encodeURIComponent(syncId)}/webhook-token`)
  );
}

export async function rotateWebhookToken(
  syncId: string
): Promise<{ synchronizerId: string; token: string }> {
  return unwrapPayload<{ synchronizerId: string; token: string }>(
    await apiPost<unknown>(`/config/synchronizers/${encodeURIComponent(syncId)}/webhook-token`)
  );
}

export async function fetchCdcStatus(): Promise<CdcStatus> {
  return unwrapPayload<CdcStatus>(await apiGet<unknown>('/config/sync/cdc-status'));
}
