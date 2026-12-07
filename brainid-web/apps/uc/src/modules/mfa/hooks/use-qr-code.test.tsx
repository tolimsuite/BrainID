import { cleanup, renderHook, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

const mocks = vi.hoisted(() => ({
  toDataURL: vi.fn()
}));

vi.mock('qrcode', () => ({
  default: { toDataURL: mocks.toDataURL }
}));

import { MFA_QR_OPTIONS } from '../model';
import { useQrCode } from './use-qr-code';

describe('useQrCode', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  afterEach(() => {
    cleanup();
  });

  it('sets the image after the dynamic import resolves', async () => {
    mocks.toDataURL.mockResolvedValue('data:image/png;base64,abc');

    const { result } = renderHook(() => useQrCode('otpauth://totp/demo?secret=abc'));

    expect(result.current).toBeNull();

    await waitFor(() => expect(result.current).toBe('data:image/png;base64,abc'));
    expect(mocks.toDataURL).toHaveBeenCalledWith('otpauth://totp/demo?secret=abc', MFA_QR_OPTIONS);
  });

  it('keeps the image null when encoding fails', async () => {
    mocks.toDataURL.mockRejectedValue(new Error('encode failed'));

    const { result } = renderHook(() => useQrCode('otpauth://totp/demo?secret=abc'));

    await waitFor(() => expect(mocks.toDataURL).toHaveBeenCalledTimes(1));
    expect(result.current).toBeNull();
  });

  it('clears the image when the uri is removed', async () => {
    mocks.toDataURL.mockResolvedValue('data:image/png;base64,abc');

    const { result, rerender } = renderHook(({ uri }: { uri?: string }) => useQrCode(uri), {
      initialProps: { uri: 'otpauth://totp/demo?secret=abc' } as { uri?: string }
    });

    await waitFor(() => expect(result.current).toBe('data:image/png;base64,abc'));

    rerender({ uri: undefined });

    await waitFor(() => expect(result.current).toBeNull());
  });

  it('ignores a late result after the uri changes', async () => {
    let resolveFirst: ((value: string) => void) | undefined;
    mocks.toDataURL
      .mockImplementationOnce(
        () =>
          new Promise<string>((resolve) => {
            resolveFirst = resolve;
          })
      )
      .mockResolvedValue('data:image/png;base64,second');

    const { result, rerender } = renderHook(({ uri }: { uri?: string }) => useQrCode(uri), {
      initialProps: { uri: 'otpauth://totp/first' }
    });

    rerender({ uri: 'otpauth://totp/second' });

    await waitFor(() => expect(result.current).toBe('data:image/png;base64,second'));

    resolveFirst?.('data:image/png;base64,first');

    await waitFor(() => expect(result.current).toBe('data:image/png;base64,second'));
    expect(mocks.toDataURL).toHaveBeenCalledTimes(2);
  });
});
