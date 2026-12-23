import { afterEach, describe, expect, it, vi } from 'vitest';

import { bindIdp } from '../src/modules/login/requests';
import { authService } from '../src/requests';

afterEach(() => {
  vi.restoreAllMocks();
});

describe('bindIdp', () => {
  it('rejects without posting when the login secret is unavailable', async () => {
    vi.spyOn(authService, 'getLoginSecret').mockResolvedValue(undefined);

    await expect(bindIdp('admin', 'secret')).rejects.toThrow(
      'Unable to obtain the login secret'
    );
  });
});
