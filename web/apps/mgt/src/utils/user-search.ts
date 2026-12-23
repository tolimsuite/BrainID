import { apiClient } from '@brainid/api-client';
import type { UserListResult } from '@brainid/api-client';

const SEARCH_PAGE_SIZE = 200;

export interface SearchUsersOptions {
  keyword?: string;
  includeAdministrator?: boolean;
}

export async function searchUsers(options: SearchUsersOptions = {}): Promise<UserListResult[]> {
  const users: UserListResult[] = [];
  let current = 1;
  for (;;) {
    const { data } = await apiClient.userManagement.mgtUserGetUserList({
      current,
      pageSize: SEARCH_PAGE_SIZE,
      keyword: options.keyword?.trim() || undefined,
      includeAdministrator: options.includeAdministrator
    });
    if (!data.success || !data.result) {
      return users;
    }
    const page = data.result.list ?? [];
    users.push(...page);
    const total = data.result.pagination?.total ?? users.length;
    if (page.length === 0 || users.length >= total) {
      return users;
    }
    current += 1;
  }
}
