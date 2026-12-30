import { apiClient } from '@brainid/api-client';
import type {
  ApiRestResultBoolean,
  AppAccessRequestResult,
  AppAccessRequestReviewParam
} from '@brainid/api-client';

import type { AppAccessRequestStatus } from './data';
import { normalizeReviewRemark } from './data';

export interface AppAccessRequestQuery {
  current?: number;
  pageSize?: number;
  status?: AppAccessRequestStatus;
  appName?: string;
  username?: string;
}

export async function getAppAccessRequestList(
  query: AppAccessRequestQuery = {}
): Promise<{ list: AppAccessRequestResult[]; total: number }> {
  const { data } = await apiClient.appAccessRequest.mgtAppAccessRequestGetAppAccessRequestList({
    current: query.current,
    pageSize: query.pageSize,
    status: query.status,
    appName: query.appName,
    username: query.username
  });
  return {
    list: data.success && data.result ? (data.result.list ?? []) : [],
    total: data.result?.pagination?.total ?? 0
  };
}

export async function approveAppAccessRequest(
  params: AppAccessRequestReviewParam
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.appAccessRequest.mgtAppAccessRequestApproveAppAccessRequest({
    appAccessRequestReviewParam: {
      id: params.id,
      remark: normalizeReviewRemark(params.remark)
    }
  });
  return data;
}

export async function rejectAppAccessRequest(
  params: AppAccessRequestReviewParam
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.appAccessRequest.mgtAppAccessRequestRejectAppAccessRequest({
    appAccessRequestReviewParam: {
      id: params.id,
      remark: normalizeReviewRemark(params.remark)
    }
  });
  return data;
}
