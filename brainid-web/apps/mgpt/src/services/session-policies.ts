import { authClient } from '../utils/client';
import { API_PREFIX } from '../utils/api-path';

export interface SessionPolicyView {
  id: string;
  maxConcurrent: number;
  idleTimeoutSeconds: number;
  absoluteTimeoutSeconds: number;
  status: number;
  createdBy?: string;
  createdDate?: string;
  modifiedBy?: string;
  modifiedDate?: string;
}

export interface SessionPolicyPage {
  page: number;
  total: number;
  totalPage: number;
  records: number;
  rows: SessionPolicyView[];
}

export interface SessionPolicyRequest {
  maxConcurrent: number;
  idleTimeoutSeconds: number;
  absoluteTimeoutSeconds: number;
  status?: number;
}

export async function fetchSessionPolicies(page = 1, size = 100): Promise<SessionPolicyPage> {
  const response = await authClient.http.get<SessionPolicyPage>(`${API_PREFIX}/session-policies`, {
    params: { page, size }
  });
  return response.data;
}

export async function createSessionPolicy(
  request: SessionPolicyRequest
): Promise<SessionPolicyView> {
  const response = await authClient.http.post<SessionPolicyView>(
    `${API_PREFIX}/session-policies`,
    request
  );
  return response.data;
}

export async function updateSessionPolicy(
  id: string,
  request: SessionPolicyRequest
): Promise<SessionPolicyView> {
  const response = await authClient.http.put<SessionPolicyView>(
    `${API_PREFIX}/session-policies/${encodeURIComponent(id)}`,
    request
  );
  return response.data;
}

export async function deleteSessionPolicy(id: string): Promise<void> {
  await authClient.http.delete(`${API_PREFIX}/session-policies/${encodeURIComponent(id)}`);
}
