import { DefaultApi } from '@brainid/api-client';

import { authClient } from '../utils/client';

const defaultApi = new DefaultApi(undefined, '', authClient.http);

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
  const response = await defaultApi.getSessionPolicies({ currentUser: {}, page, size });
  return response.data as SessionPolicyPage;
}

export async function createSessionPolicy(
  request: SessionPolicyRequest
): Promise<SessionPolicyView> {
  const response = await defaultApi.postSessionPolicies({
    currentUser: {},
    sessionPolicyRequest: request
  });
  return response.data as SessionPolicyView;
}

export async function updateSessionPolicy(
  id: string,
  request: SessionPolicyRequest
): Promise<SessionPolicyView> {
  const response = await defaultApi.putSessionPoliciesById({
    id,
    currentUser: {},
    sessionPolicyRequest: request
  });
  return response.data as SessionPolicyView;
}

export async function deleteSessionPolicy(id: string): Promise<void> {
  await defaultApi.deleteSessionPoliciesById({ id, currentUser: {} });
}
