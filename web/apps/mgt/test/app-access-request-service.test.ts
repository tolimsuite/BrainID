import { beforeEach, describe, expect, it, vi } from 'vitest';

const mocks = vi.hoisted(() => ({
  mgtAppAccessRequestGetAppAccessRequestList: vi.fn(),
  mgtAppAccessRequestApproveAppAccessRequest: vi.fn(),
  mgtAppAccessRequestRejectAppAccessRequest: vi.fn()
}));

vi.mock('@brainid/api-client', () => ({
  apiClient: {
    appAccessRequest: {
      mgtAppAccessRequestGetAppAccessRequestList:
        mocks.mgtAppAccessRequestGetAppAccessRequestList,
      mgtAppAccessRequestApproveAppAccessRequest:
        mocks.mgtAppAccessRequestApproveAppAccessRequest,
      mgtAppAccessRequestRejectAppAccessRequest:
        mocks.mgtAppAccessRequestRejectAppAccessRequest
    }
  }
}));

import {
  approveAppAccessRequest,
  getAppAccessRequestList,
  rejectAppAccessRequest
} from '../src/modules/app/app-access-request/service';

beforeEach(() => {
  vi.clearAllMocks();
});

describe('getAppAccessRequestList', () => {
  it('forwards pagination, status, app name and username filters', async () => {
    mocks.mgtAppAccessRequestGetAppAccessRequestList.mockResolvedValue({
      data: {
        success: true,
        result: {
          list: [{ id: 'req-1', status: 'PENDING' }],
          pagination: { total: 12 }
        }
      }
    });

    await expect(
      getAppAccessRequestList({
        current: 2,
        pageSize: 20,
        status: 'PENDING',
        appName: 'Console',
        username: 'alice'
      })
    ).resolves.toEqual({
      list: [{ id: 'req-1', status: 'PENDING' }],
      total: 12
    });
    expect(mocks.mgtAppAccessRequestGetAppAccessRequestList).toHaveBeenCalledWith({
      current: 2,
      pageSize: 20,
      status: 'PENDING',
      appName: 'Console',
      username: 'alice'
    });
  });

  it('returns an empty page when the request is unsuccessful', async () => {
    mocks.mgtAppAccessRequestGetAppAccessRequestList.mockResolvedValue({
      data: { success: false, message: 'unavailable' }
    });

    await expect(getAppAccessRequestList()).resolves.toEqual({ list: [], total: 0 });
  });
});

describe('app access request review', () => {
  it('approves with a trimmed remark', async () => {
    mocks.mgtAppAccessRequestApproveAppAccessRequest.mockResolvedValue({
      data: { success: true, result: true }
    });

    await expect(
      approveAppAccessRequest({ id: 'req-1', remark: '  同意  ' })
    ).resolves.toEqual({ success: true, result: true });
    expect(mocks.mgtAppAccessRequestApproveAppAccessRequest).toHaveBeenCalledWith({
      appAccessRequestReviewParam: { id: 'req-1', remark: '同意' }
    });
  });

  it('rejects with a blank remark omitted', async () => {
    mocks.mgtAppAccessRequestRejectAppAccessRequest.mockResolvedValue({
      data: { success: true, result: true }
    });

    await rejectAppAccessRequest({ id: 'req-2', remark: '   ' });
    expect(mocks.mgtAppAccessRequestRejectAppAccessRequest).toHaveBeenCalledWith({
      appAccessRequestReviewParam: { id: 'req-2', remark: undefined }
    });
  });
});
