import { SIEMApi } from '@brainid/api-client';

import { authClient } from '../utils/client';

const siemApi = new SIEMApi(undefined, '', authClient.http);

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
  const response = await siemApi.getSiemTargets({ currentUser: {}, page, size });
  return response.data as SiemTargetPage;
}

export async function createSiemTarget(request: SiemTargetRequest): Promise<SiemTargetView> {
  const response = await siemApi.postSiemTargets({
    currentUser: {},
    targetRequest: request
  });
  return response.data as SiemTargetView;
}

export async function updateSiemTarget(
  id: string,
  request: SiemTargetRequest
): Promise<SiemTargetView> {
  const response = await siemApi.putSiemTargetsById({
    id,
    currentUser: {},
    targetRequest: request
  });
  return response.data as SiemTargetView;
}

export async function deleteSiemTarget(id: string): Promise<void> {
  await siemApi.deleteSiemTargetsById({ id, currentUser: {} });
}

export async function testSiemTarget(targetId: string): Promise<SiemTestResult> {
  const response = await siemApi.postSiemTest({
    currentUser: {},
    testRequest: { targetId }
  });
  return response.data as SiemTestResult;
}
