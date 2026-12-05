import { describe, expect, it } from 'vitest';

import { isValidAvatarFile } from '../src/utils/avatar';

describe('isValidAvatarFile', () => {
  it('accepts a supported image below the size limit', () => {
    expect(isValidAvatarFile({ type: 'image/png', size: 1024 })).toBe(true);
  });

  it('rejects unsupported image types', () => {
    expect(isValidAvatarFile({ type: 'image/gif', size: 1024 })).toBe(false);
  });

  it('rejects files above two megabytes', () => {
    expect(isValidAvatarFile({ type: 'image/jpeg', size: 2 * 1024 * 1024 + 1 })).toBe(false);
  });

  it('rejects empty files', () => {
    expect(isValidAvatarFile({ type: 'image/webp', size: 0 })).toBe(false);
  });
});