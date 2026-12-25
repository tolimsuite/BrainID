import { apiClient } from '@brainid/api-client';
import type { UserData } from '@brainid/site-ui';
import { searchUsers } from '@/utils/user-search';

interface ExceptionUserSource {
  id?: string;
  username?: string;
  fullName?: string;
  avatar?: string;
  orgDisplayPath?: string;
}

function toUserData(user: ExceptionUserSource): UserData {
  return {
    id: user.id ?? '',
    username: user.username ?? '',
    fullName: user.fullName ?? user.username ?? '',
    avatar: user.avatar,
    orgDisplayPath: user.orgDisplayPath
  };
}

export async function searchExceptionUsers(keyword?: string): Promise<UserData[]> {
  const users = await searchUsers({ keyword, includeAdministrator: true });
  return users.map(toUserData);
}

export async function fetchExceptionUsersByIds(ids: string[]): Promise<UserData[]> {
  if (ids.length === 0) {
    return [];
  }
  const { data } = await apiClient.userManagement.mgtUserBatchGetUser({ ids });
  return (data.success ? (data.result ?? []) : []).map(toUserData);
}
