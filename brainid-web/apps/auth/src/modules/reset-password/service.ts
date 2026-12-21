import { apiClient } from '@brainid/api-client';
import type { ApiRestResultBoolean } from '@brainid/api-client';

export async function resetPassword(
  oldPassword: string,
  newPassword: string
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.account.ucAccountResetPassword({
    resetPasswordRequest: { oldPassword, newPassword }
  });
  return data;
}
