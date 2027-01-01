import { apiBasePath } from '@brainid/api-client';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { bindIdp, redirectToContinue } from '../src/modules/login/requests';
import { authService } from '../src/requests';

const originalLocation = window.location;

function mockLocation(pathname: string, search: string) {
  const replace = vi.fn();
  Object.defineProperty(window, 'location', {
    configurable: true,
    value: { pathname, search, replace }
  });
  return replace;
}

afterEach(() => {
  vi.restoreAllMocks();
  Object.defineProperty(window, 'location', {
    configurable: true,
    value: originalLocation
  });
});

describe('bindIdp', () => {
  it('rejects without posting when the login secret is unavailable', async () => {
    vi.spyOn(authService, 'getLoginSecret').mockResolvedValue(undefined);

    await expect(bindIdp('admin', 'secret')).rejects.toThrow(
      'Unable to obtain the login secret'
    );
  });
});

describe('redirectToContinue', () => {
  it('navigates to a safe redirect query on the login page', () => {
    const replace = mockLocation('/login', '?redirect=%2Fauthorize%3Ftoken%3Dabc');

    redirectToContinue();

    expect(replace).toHaveBeenCalledWith('/authorize?token=abc');
  });

  it('falls back to the continue endpoint when no redirect is present', () => {
    const replace = mockLocation('/login', '');

    redirectToContinue();

    expect(replace).toHaveBeenCalledWith(`${apiBasePath}/login/continue`);
  });

  it.each([
    '?redirect=%2F%2Fevil.example',
    '?redirect=https%3A%2F%2Fevil.example',
    '?redirect=%2F..%2F%2Fevil.example',
    '?redirect=%2F.%2F..%2F%2Fevil.example',
    '?redirect=%2F%2e%2e%2F%2Fevil.example'
  ])(
    'ignores an unsafe redirect query %s',
    (search) => {
      const replace = mockLocation('/login', search);

      redirectToContinue();

      expect(replace).toHaveBeenCalledWith(`${apiBasePath}/login/continue`);
    }
  );

  it('falls back to the continue endpoint outside the login page', () => {
    const replace = mockLocation('/reset-password', '?redirect=%2Fauthorize');

    redirectToContinue();

    expect(replace).toHaveBeenCalledWith(`${apiBasePath}/login/continue`);
  });
});
