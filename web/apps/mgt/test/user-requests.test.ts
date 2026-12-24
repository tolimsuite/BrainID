import { beforeEach, describe, expect, it, vi } from 'vitest';

const mocks = vi.hoisted(() => ({
  mgtUserGetUserList: vi.fn()
}));

vi.mock('@brainid/api-client', () => ({
  apiClient: {
    userManagement: {
      mgtUserGetUserList: mocks.mgtUserGetUserList
    }
  }
}));

import { getUserList } from '../src/modules/account/user-list/requests';

beforeEach(() => {
  mocks.mgtUserGetUserList.mockReset();
  mocks.mgtUserGetUserList.mockResolvedValue({
    data: { success: true, result: { list: [], pagination: { total: 0 } } }
  });
});

describe('getUserList', () => {
  it('forwards the dataOrigin filter to the user list endpoint', async () => {
    await getUserList({ current: 1, pageSize: 10, dataOrigin: 'feishu' });

    expect(mocks.mgtUserGetUserList).toHaveBeenCalledWith(
      expect.objectContaining({ dataOrigin: 'feishu' })
    );
  });
});
