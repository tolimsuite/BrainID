import { apiBasePath, axiosInstance } from '@brainid/api-client';

import type {
  AuthorizeApiEnvelope,
  AuthorizeApproveResult,
  AuthorizeDenyResult,
  AuthorizeInfo,
  AuthorizeSwitchAccountResult
} from './model';

export async function fetchAuthorizeInfo(
  token: string
): Promise<AuthorizeApiEnvelope<AuthorizeInfo>> {
  const { data } = await axiosInstance.get<AuthorizeApiEnvelope<AuthorizeInfo>>(
    `${apiBasePath}/authorize/info`,
    { params: { token } }
  );
  return data;
}

export async function approveAuthorize(
  token: string
): Promise<AuthorizeApiEnvelope<AuthorizeApproveResult>> {
  const { data } = await axiosInstance.post<AuthorizeApiEnvelope<AuthorizeApproveResult>>(
    `${apiBasePath}/authorize/approve`,
    { token }
  );
  return data;
}

export async function denyAuthorize(
  token: string
): Promise<AuthorizeApiEnvelope<AuthorizeDenyResult>> {
  const { data } = await axiosInstance.post<AuthorizeApiEnvelope<AuthorizeDenyResult>>(
    `${apiBasePath}/authorize/deny`,
    { token }
  );
  return data;
}

export async function switchAuthorizeAccount(
  token: string
): Promise<AuthorizeApiEnvelope<AuthorizeSwitchAccountResult>> {
  const { data } = await axiosInstance.post<AuthorizeApiEnvelope<AuthorizeSwitchAccountResult>>(
    `${apiBasePath}/authorize/switch-account`,
    { token }
  );
  return data;
}
