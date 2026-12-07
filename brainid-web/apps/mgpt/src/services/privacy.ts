import { apiGet, apiPost, toPage, unwrapPayload, type ApiPage } from './http';

export interface GdprRequest {
  id: string;
  userId: string;
  username: string;
  type: string;
  status: string;
  requestedDate?: string;
  completedDate?: string;
  detail?: string;
}

export async function fetchGdprRequests(
  page = 1,
  size = 20,
  filter: { userId?: string; type?: string; status?: string } = {}
): Promise<ApiPage<GdprRequest>> {
  return toPage<GdprRequest>(await apiGet<unknown>('/gdpr-requests', { page, size, ...filter }));
}

export async function fetchGdprRequest(id: string): Promise<GdprRequest> {
  return unwrapPayload<GdprRequest>(
    await apiGet<unknown>(`/gdpr-requests/${encodeURIComponent(id)}`)
  );
}

export async function executeGdprRequest(id: string): Promise<GdprRequest> {
  return unwrapPayload<GdprRequest>(
    await apiPost<unknown>(`/gdpr-requests/${encodeURIComponent(id)}/execute`)
  );
}
