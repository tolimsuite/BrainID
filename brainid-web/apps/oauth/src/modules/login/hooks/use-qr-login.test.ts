import { act, renderHook } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import type { BrainIdSession } from '@brainid/authentication';

import { useQrLogin } from './use-qr-login';

const mocks = vi.hoisted(() => ({
  qrTicket: vi.fn(),
  qrStatus: vi.fn(),
  toDataURL: vi.fn(),
  toastError: vi.fn()
}));

vi.mock('qrcode', () => ({
  default: { toDataURL: mocks.toDataURL }
}));

vi.mock('../../../utils/client', () => ({
  authClient: {
    qrTicket: mocks.qrTicket,
    qrStatus: mocks.qrStatus
  }
}));

vi.mock('@brainid/share-ui', () => ({
  toast: { error: mocks.toastError }
}));

const session = {
  accessToken: 'token',
  type: 'Bearer',
  expiresAt: Date.now() + 3600,
  authorities: [],
  user: {}
} as BrainIdSession;

describe('useQrLogin', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.useFakeTimers();
    mocks.qrTicket.mockResolvedValue({
      ticket: 'ticket',
      pollToken: 'poll-token',
      scanUrl: 'https://example.com/scan'
    });
    mocks.toDataURL.mockResolvedValue('data:image/png;base64,qr');
  });

  afterEach(() => {
    vi.useRealTimers();
    Object.defineProperty(document, 'visibilityState', {
      configurable: true,
      get: () => 'visible'
    });
  });

  it('polls the ticket until the session is authorized', async () => {
    mocks.qrStatus
      .mockResolvedValueOnce({ status: 'PENDING' })
      .mockResolvedValueOnce({ status: 'SCANNED' })
      .mockResolvedValueOnce({ status: 'AUTHORIZED', session });
    const onSession = vi.fn();
    const { result } = renderHook(() =>
      useQrLogin({ enabled: true, notice: undefined, onSession })
    );

    await act(async () => {
      await vi.advanceTimersByTimeAsync(0);
    });
    expect(result.current.state).toBe('PENDING');

    await act(async () => {
      await vi.advanceTimersByTimeAsync(2000);
    });
    expect(result.current.state).toBe('SCANNED');

    await act(async () => {
      await vi.advanceTimersByTimeAsync(2000);
    });
    expect(onSession).toHaveBeenCalledWith(session);
  });

  it('waits for the tab to become visible before polling', async () => {
    Object.defineProperty(document, 'visibilityState', {
      configurable: true,
      get: () => 'hidden'
    });
    mocks.qrStatus.mockResolvedValue({ status: 'PENDING' });
    const { result } = renderHook(() =>
      useQrLogin({ enabled: true, notice: undefined, onSession: vi.fn() })
    );

    await act(async () => {
      await vi.advanceTimersByTimeAsync(0);
    });
    expect(mocks.qrStatus).not.toHaveBeenCalled();

    Object.defineProperty(document, 'visibilityState', {
      configurable: true,
      get: () => 'visible'
    });
    act(() => {
      document.dispatchEvent(new Event('visibilitychange'));
    });

    await act(async () => {
      await Promise.resolve();
      await Promise.resolve();
    });
    expect(mocks.qrStatus).toHaveBeenCalledTimes(1);
    expect(result.current.state).toBe('PENDING');
  });
});
