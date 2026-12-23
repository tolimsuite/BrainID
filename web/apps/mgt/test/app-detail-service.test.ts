import { beforeEach, describe, expect, it, vi } from 'vitest';

const mocks = vi.hoisted(() => ({
  mgtAppGroupGetAppGroupList: vi.fn()
}));

vi.mock('@brainid/api-client', () => ({
  apiClient: {
    appGroupManagement: {
      mgtAppGroupGetAppGroupList: mocks.mgtAppGroupGetAppGroupList
    }
  }
}));

import { getAllAppGroupList } from '../src/modules/app/app-detail/service';

beforeEach(() => {
  mocks.mgtAppGroupGetAppGroupList.mockReset();
});

describe('getAllAppGroupList', () => {
  it('loads app groups from the paged mgt endpoint', async () => {
    mocks.mgtAppGroupGetAppGroupList.mockResolvedValue({
      data: {
        success: true,
        result: {
          list: [
            { id: 'group-1', name: '用户中心应用' },
            { id: 'group-2', name: '管理应用' }
          ],
          pagination: { total: 2 }
        }
      }
    });

    await expect(getAllAppGroupList()).resolves.toEqual([
      { label: '用户中心应用', value: 'group-1' },
      { label: '管理应用', value: 'group-2' }
    ]);
    expect(mocks.mgtAppGroupGetAppGroupList).toHaveBeenCalledWith({
      current: 1,
      pageSize: 200
    });
  });

  it('skips entries without an id and defaults a missing name', async () => {
    mocks.mgtAppGroupGetAppGroupList.mockResolvedValue({
      data: {
        success: true,
        result: {
          list: [{ name: '缺少标识' }, { id: 'group-3' }, { id: '', name: '空标识' }]
        }
      }
    });

    await expect(getAllAppGroupList()).resolves.toEqual([{ label: '', value: 'group-3' }]);
  });

  it('returns no options when the request is unsuccessful', async () => {
    mocks.mgtAppGroupGetAppGroupList.mockResolvedValue({
      data: { success: false, message: 'unavailable' }
    });

    await expect(getAllAppGroupList()).resolves.toEqual([]);
  });
});
