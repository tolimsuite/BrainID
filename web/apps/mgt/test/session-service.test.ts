import { beforeEach, describe, expect, it, vi } from 'vitest';

const mocks = vi.hoisted(() => ({
  ucSessionManageList: vi.fn(),
  ucSessionManageRemove: vi.fn(),
  mgtSessionManageRemoveByDevice: vi.fn(),
  mgtSessionManageRemoveAll: vi.fn()
}));

vi.mock('@brainid/api-client', () => ({
  apiClient: {
    sessionManagement: {
      ucSessionManageList: mocks.ucSessionManageList,
      ucSessionManageRemove: mocks.ucSessionManageRemove,
      mgtSessionManageRemoveByDevice: mocks.mgtSessionManageRemoveByDevice,
      mgtSessionManageRemoveAll: mocks.mgtSessionManageRemoveAll
    }
  }
}));

import {
  getSessionList,
  removeAllByUser,
  removeByDevice,
  removeSessions
} from '../src/modules/monitor/session/service';

beforeEach(() => {
  mocks.ucSessionManageList.mockReset();
  mocks.ucSessionManageRemove.mockReset();
  mocks.mgtSessionManageRemoveByDevice.mockReset();
  mocks.mgtSessionManageRemoveAll.mockReset();
  mocks.ucSessionManageList.mockResolvedValue({
    data: { success: true, result: [] }
  });
  mocks.ucSessionManageRemove.mockResolvedValue({
    data: { success: true, result: true }
  });
  mocks.mgtSessionManageRemoveByDevice.mockResolvedValue({
    data: { success: true, result: true }
  });
  mocks.mgtSessionManageRemoveAll.mockResolvedValue({
    data: { success: true, result: true }
  });
});

describe('session service', () => {
  it('sends session filters as flat list request fields', async () => {
    await getSessionList({
      current: 1,
      pageSize: 10,
      username: 'alice',
      userType: 'admin',
      appCode: 'mgt',
      loginType: 'sso_client',
      deviceId: 'device-1'
    });

    expect(mocks.ucSessionManageList).toHaveBeenCalledTimes(1);
    const params = mocks.ucSessionManageList.mock.calls[0]?.[0] as Record<string, unknown>;
    expect(params).toEqual({
      username: 'alice',
      userType: 'admin',
      userId: undefined,
      appCode: 'mgt',
      loginType: 'sso_client',
      deviceId: 'device-1'
    });
    expect(params).not.toHaveProperty('params');
  });

  it('sends session ids directly to the remove endpoint', async () => {
    await removeSessions('session-1,session-2');

    expect(mocks.ucSessionManageRemove).toHaveBeenCalledWith({
      sessionIds: 'session-1,session-2'
    });
  });

  it('terminates device sessions through the administrator endpoint', async () => {
    await removeByDevice({ userId: 'user-1', deviceId: 'device-1' });

    expect(mocks.mgtSessionManageRemoveByDevice).toHaveBeenCalledWith({
      userId: 'user-1',
      username: undefined,
      deviceId: 'device-1'
    });
  });

  it('terminates all sessions for a user through the administrator endpoint', async () => {
    const result = await removeAllByUser({ userId: 'user-1', username: 'alice' });

    expect(mocks.mgtSessionManageRemoveAll).toHaveBeenCalledWith({
      userId: 'user-1',
      username: 'alice'
    });
    expect(result).toEqual({ success: true, result: true });
  });
});
