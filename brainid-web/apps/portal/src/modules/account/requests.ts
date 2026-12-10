import { apiClient } from '@brainid/api-client';
import type {
  ApiRestResultBoolean,
  BoundIdpListResult,
  ChangeEmailRequest,
  ChangePasswordRequest,
  ChangePhoneRequest,
  PrepareChangeEmailRequest,
  PrepareChangePasswordRequest,
  PrepareChangePhoneRequest,
  UpdateUserInfoRequest
} from '@brainid/api-client';

export async function fetchBoundIdpList(): Promise<BoundIdpListResult[]> {
  const { data } = await apiClient.account.portalAccountGetBoundIdpList();
  return data.success ? (data.result ?? []) : [];
}

export async function unbindIdp(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.account.portalAccountUnbindIdp({ id });
  return data;
}

export async function changeBaseInfo(
  request: UpdateUserInfoRequest
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.account.portalAccountChangeInfo({
    updateUserInfoRequest: request
  });
  return data;
}

export async function prepareChangePassword(
  channel: ChangePasswordRequest['channel']
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.account.portalAccountPrepareChangePassword({
    prepareChangePasswordRequest: { channel }
  });
  return data;
}

export async function changePassword(
  request: ChangePasswordRequest
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.account.portalAccountChangePassword({
    changePasswordRequest: request
  });
  return data;
}

export async function prepareChangePhone(
  request: PrepareChangePhoneRequest
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.account.portalAccountPrepareChangePhone({
    prepareChangePhoneRequest: request
  });
  return data;
}

export async function changePhone(request: ChangePhoneRequest): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.account.portalAccountChangePhone({
    changePhoneRequest: request
  });
  return data;
}

export async function prepareChangeEmail(
  request: PrepareChangeEmailRequest
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.account.portalAccountPrepareChangeEmail({
    prepareChangeEmailRequest: request
  });
  return data;
}

export async function changeEmail(request: ChangeEmailRequest): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.account.portalAccountChangeEmail({
    changeEmailRequest: request
  });
  return data;
}

export async function uploadAvatar(file: File): Promise<string | undefined> {
  const { data } = await apiClient.storageFiles.communalStorageFileUploadFile({ file });
  const result = data.success ? (data.result as unknown as string | undefined) : undefined;
  return typeof result === 'string' && result ? result : undefined;
}
