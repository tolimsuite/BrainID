import { act, cleanup, renderHook, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import type { OauthApproval } from '../../../utils/uc-api';

const mocks = vi.hoisted(() => ({
  t: vi.fn((key: string) => key),
  toastError: vi.fn()
}));

vi.mock('@brainid/share-ui', () => ({
  toast: { error: mocks.toastError, success: vi.fn() }
}));

vi.mock('../../../i18n', () => ({
  i18n: { t: mocks.t },
  useI18n: () => ({ locale: 'en', setLocale: vi.fn(), t: mocks.t })
}));

vi.mock('../../../utils/uc-api', () => ({
  ucApi: {
    approval: vi.fn(),
    approve: vi.fn()
  }
}));

import { useOauthApproval } from './use-oauth-approval';
import { ucApi } from '../../../utils/uc-api';

const approval = vi.mocked(ucApi.approval);
const approve = vi.mocked(ucApi.approve);

const approvalPayload: OauthApproval = {
  clientId: 'client-1',
  appName: 'Demo App',
  scopes: ['openid', 'profile'],
  approvalPrompt: 'consent'
};

describe('useOauthApproval', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  afterEach(() => {
    cleanup();
  });

  it('loads the approval and preselects every requested scope', async () => {
    approval.mockResolvedValueOnce(approvalPayload);

    const { result } = renderHook(() => useOauthApproval('approval-token'));

    expect(result.current.approval).toBeNull();

    await waitFor(() => expect(result.current.approval?.appName).toBe('Demo App'));

    expect(approval).toHaveBeenCalledWith('approval-token');
    expect([...result.current.selected]).toEqual(['openid', 'profile']);
    expect(result.current.loadFailed).toBe(false);
    expect(approve).not.toHaveBeenCalled();
  });

  it('adds and removes scopes without mutating the previous selection', async () => {
    approval.mockResolvedValueOnce(approvalPayload);

    const { result } = renderHook(() => useOauthApproval('approval-token'));
    await waitFor(() => expect(result.current.approval).not.toBeNull());
    const initialSelection = result.current.selected;

    act(() => result.current.toggle('profile', false));

    expect(result.current.selected.has('profile')).toBe(false);
    expect(result.current.selected.has('openid')).toBe(true);
    expect(initialSelection.has('profile')).toBe(true);

    act(() => result.current.toggle('email', true));

    expect([...result.current.selected]).toEqual(['openid', 'email']);
  });

  it('submits only the selected scopes with the approved decision', async () => {
    approval.mockResolvedValueOnce(approvalPayload);
    approve.mockResolvedValue('https://client.example/callback');

    const { result } = renderHook(() => useOauthApproval('approval-token'));
    await waitFor(() => expect(result.current.approval).not.toBeNull());

    act(() => result.current.toggle('profile', false));

    await act(async () => {
      await result.current.submit(true);
    });

    expect(approve).toHaveBeenCalledWith('approval-token', true, ['openid']);
    expect(mocks.toastError).not.toHaveBeenCalled();
  });

  it('auto-approves every scope when the prompt mode is auto', async () => {
    approval.mockResolvedValueOnce({ ...approvalPayload, approvalPrompt: 'auto' });
    approve.mockResolvedValue('https://client.example/callback');

    const { result } = renderHook(() => useOauthApproval('approval-token'));

    await waitFor(() =>
      expect(approve).toHaveBeenCalledWith('approval-token', true, ['openid', 'profile'])
    );
    expect(result.current.approval?.approvalPrompt).toBe('auto');
    expect(result.current.loadFailed).toBe(false);
  });

  it('reports a submission without a redirect and clears the busy flag', async () => {
    approval.mockResolvedValueOnce(approvalPayload);
    approve.mockResolvedValue('');

    const { result } = renderHook(() => useOauthApproval('approval-token'));
    await waitFor(() => expect(result.current.approval).not.toBeNull());

    await act(async () => {
      await result.current.submit(false);
    });

    expect(approve).toHaveBeenCalledWith('approval-token', false, ['openid', 'profile']);
    expect(mocks.toastError).toHaveBeenCalledWith('Approval was rejected', {
      id: 'approval-submit',
      duration: 8000
    });
    expect(result.current.busy).toBe(false);
  });

  it('reports load failures and recovers on retry', async () => {
    approval.mockRejectedValueOnce(new Error('expired')).mockResolvedValueOnce(approvalPayload);

    const { result } = renderHook(() => useOauthApproval('approval-token'));

    await waitFor(() => expect(result.current.loadFailed).toBe(true));
    expect(mocks.toastError).toHaveBeenCalledWith('expired', {
      id: 'approval-load',
      duration: 8000
    });

    act(() => result.current.retry());

    await waitFor(() => expect(result.current.approval?.appName).toBe('Demo App'));
    expect(result.current.loadFailed).toBe(false);
  });

  it('does not load anything without an approval token', () => {
    renderHook(() => useOauthApproval(''));

    expect(approval).not.toHaveBeenCalled();
  });
});
