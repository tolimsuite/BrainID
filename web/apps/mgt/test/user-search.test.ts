import { beforeEach, describe, expect, it, vi } from 'vitest';

const mocks = vi.hoisted(() => ({
  mgtUserGetUserList: vi.fn()
}));

vi.mock('@brainid/api-client', () => ({
  apiClient: { userManagement: { mgtUserGetUserList: mocks.mgtUserGetUserList } }
}));

import { searchUsers } from '../src/utils/user-search';

describe('searchUsers', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('loads all pages and searches by keyword including administrators when requested', async () => {
    const firstPage = Array.from({ length: 200 }, (_, index) => ({ id: `user-${index}` }));
    mocks.mgtUserGetUserList
      .mockResolvedValueOnce({
        data: {
          success: true,
          result: { list: firstPage, pagination: { current: 1, total: 201 } }
        }
      })
      .mockResolvedValueOnce({
        data: {
          success: true,
          result: { list: [{ id: 'user-200' }], pagination: { current: 2, total: 201 } }
        }
      });

    const users = await searchUsers({ keyword: ' 刘 ', includeAdministrator: true });

    expect(users).toHaveLength(201);
    expect(mocks.mgtUserGetUserList).toHaveBeenNthCalledWith(1, {
      current: 1,
      pageSize: 200,
      keyword: '刘',
      includeAdministrator: true
    });
    expect(mocks.mgtUserGetUserList).toHaveBeenNthCalledWith(2, {
      current: 2,
      pageSize: 200,
      keyword: '刘',
      includeAdministrator: true
    });
  });

  it('stops after an empty page', async () => {
    mocks.mgtUserGetUserList.mockResolvedValue({
      data: { success: true, result: { list: [], pagination: { current: 1, total: 0 } } }
    });

    await expect(searchUsers()).resolves.toEqual([]);
    expect(mocks.mgtUserGetUserList).toHaveBeenCalledTimes(1);
  });
});
