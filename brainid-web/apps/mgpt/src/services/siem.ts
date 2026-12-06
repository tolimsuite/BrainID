import { authClient } from '../utils/client';
import { API_PREFIX } from '../utils/api-path';

export interface SiemTargetView {
  id: string;
  name: string;
  host: string;
  port: number;
  protocol: string;
  format: string;
  facility: number;
  tls: boolean;
  status: number;
  createdBy?: string;
  createdDate?: string;
}

export interface SiemTargetPage {
  page: number;
  total: number;
  totalPage: number;
  records: number;
  rows: SiemTargetView[];
}

export interface SiemTargetRequest {
  name: string;
  host: string;
  port: number;
  protocol: string;
  format: string;
  facility?: number;
  tls?: boolean;
  status?: number;
}

export interface SiemTestResult {
  delivered: boolean;
  error?: string;
}

export async function fetchSiemTargets(page = 1, size = 100): Promise<SiemTargetPage> {
  const response = await authClient.http.get<SiemTargetPage>(`${API_PREFIX}/siem/targets`, {
    params: { page, size }
  });
  return response.data;
}

export async function createSiemTarget(request: SiemTargetRequest): Promise<SiemTargetView> {
  const response = await authClient.http.post<SiemTargetView>(
    `${API_PREFIX}/siem/targets`,
    request
  );
  return response.data;
}

export async function updateSiemTarget(
  id: string,
  request: SiemTargetRequest
): Promise<SiemTargetView> {
  const response = await authClient.http.put<SiemTargetView>(
    `${API_PREFIX}/siem/targets/${encodeURIComponent(id)}`,
    request
  );
  return response.data;
}

export async function deleteSiemTarget(id: string): Promise<void> {
  await authClient.http.delete(`${API_PREFIX}/siem/targets/${encodeURIComponent(id)}`);
}

export async function testSiemTarget(targetId: string): Promise<SiemTestResult> {
  const response = await authClient.http.post<SiemTestResult>(`${API_PREFIX}/siem/test`, {
    targetId
  });
  return response.data;
}
