import { describe, expect, it } from 'vitest';

import {
  deviceApprovalUrl,
  formatUserCode,
  isCompleteUserCode,
  normalizeUserCode,
  readDeviceUserCode
} from './device';

describe('device user codes', () => {
  it('normalizes case, separators, and length', () => {
    expect(normalizeUserCode('bczd-fghj')).toBe('BCZDFGHJ');
    expect(normalizeUserCode(' bdfg hjkm ')).toBe('BDFGHJKM');
    expect(normalizeUserCode('bcdf-ghjk-mnpq')).toBe('BCDFGHJK');
    expect(normalizeUserCode('bczd!fghj')).toBe('BCZDFGHJ');
  });

  it('treats only eight characters as complete', () => {
    expect(isCompleteUserCode('BCZDFGHJ')).toBe(true);
    expect(isCompleteUserCode('bczd-fghj')).toBe(true);
    expect(isCompleteUserCode('BCZD')).toBe(false);
  });

  it('groups the code for display', () => {
    expect(formatUserCode('bczd-fghj')).toBe('BCZD FGHJ');
    expect(formatUserCode('BCZD')).toBe('BCZD');
  });

  it('reads the code from the search string', () => {
    expect(readDeviceUserCode('?user_code=bczd-fghj')).toBe('BCZDFGHJ');
    expect(readDeviceUserCode('?user_code=%20')).toBe('');
    expect(readDeviceUserCode('')).toBe('');
  });

  it('builds the return url used after sign-in', () => {
    expect(deviceApprovalUrl('https://oauth.example.com', 'bczd-fghj')).toBe(
      'https://oauth.example.com/device?user_code=BCZDFGHJ'
    );
  });
});
