import { apiClient } from '@brainid/api-client';
import type {
  ApiRestResultBoolean,
  BoundIdpListResult,
  ChangeEmailRequest,
  ChangePasswordRequest,
  ChangePhoneRequest,
  OnlineSession,
  PrepareChangeEmailRequest,
  PrepareChangePasswordRequest,
  PrepareChangePhoneRequest,
  UpdateUserInfoRequest
} from '@brainid/api-client';

import type { LoginRecordPage } from './model';

export type AccountOnlineSession = OnlineSession;

export async function fetchBoundIdpList(): Promise<BoundIdpListResult[]> {
  const { data } = await apiClient.account.ucAccountGetBoundIdpList();
  return data.success ? (data.result ?? []) : [];
}

export async function unbindIdp(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.account.ucAccountUnbindIdp({ id });
  return data;
}

export async function changeBaseInfo(
  request: UpdateUserInfoRequest
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.account.ucAccountChangeInfo({
    updateUserInfoRequest: request
  });
  return data;
}

export async function prepareChangePassword(
  channel: ChangePasswordRequest['channel']
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.account.ucAccountPrepareChangePassword({
    prepareChangePasswordRequest: { channel }
  });
  return data;
}

export async function changePassword(
  request: ChangePasswordRequest
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.account.ucAccountChangePassword({
    changePasswordRequest: request
  });
  return data;
}

export async function prepareChangePhone(
  request: PrepareChangePhoneRequest
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.account.ucAccountPrepareChangePhone({
    prepareChangePhoneRequest: request
  });
  return data;
}

export async function changePhone(request: ChangePhoneRequest): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.account.ucAccountChangePhone({
    changePhoneRequest: request
  });
  return data;
}

export async function prepareChangeEmail(
  request: PrepareChangeEmailRequest
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.account.ucAccountPrepareChangeEmail({
    prepareChangeEmailRequest: request
  });
  return data;
}

export async function changeEmail(request: ChangeEmailRequest): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.account.ucAccountChangeEmail({
    changeEmailRequest: request
  });
  return data;
}

export async function uploadAvatar(file: File): Promise<string | undefined> {
  const { data } = await apiClient.storageFiles.communalStorageFileUploadFile({ file });
  const result = data.success ? (data.result as unknown as string | undefined) : undefined;
  return typeof result === 'string' && result ? result : undefined;
}

export async function fetchOnlineSessions(): Promise<AccountOnlineSession[]> {
  const { data } = await apiClient.sessionManagement.ucSessionManageList({});
  if (!data.success) {
    throw new Error(data.message || 'session_list_request_failed');
  }
  return data.result ?? [];
}

export async function removeSessionDevice(deviceId: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.sessionManagement.ucSessionManageRemoveDevice({ deviceId });
  return data;
}

export async function removeSession(sessionIds: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.sessionManagement.ucSessionManageRemove({ sessionIds });
  return data;
}

export interface LoginRecordQuery {
  current: number;
  pageSize: number;
}

export async function fetchLoginRecords(query: LoginRecordQuery): Promise<LoginRecordPage> {
  const { data } = await apiClient.account.ucAccountGetLoginRecordList({
    current: query.current,
    pageSize: query.pageSize
  });
  if (!data.success) {
    throw new Error(data.message || 'login_record_request_failed');
  }
  const result = data.result;
  const items = Array.isArray(result?.list) ? result.list : [];
  return {
    items,
    total: result?.pagination?.total ?? items.length,
    current: result?.pagination?.current ?? query.current
  };
}
