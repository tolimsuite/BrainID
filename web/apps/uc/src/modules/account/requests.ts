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

export async function fetchOnlineSessions(): Promise<OnlineSession[]> {
  const { data } = await apiClient.sessionManagement.ucSessionManageList({});
  return data.success ? (data.result ?? []) : [];
}

export async function removeSessionDevice(deviceId: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.sessionManagement.ucSessionManageRemoveDevice({ deviceId });
  return data;
}

export async function removeSession(sessionId: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.sessionManagement.ucSessionManageRemove({ sessionIds: sessionId });
  return data;
}
