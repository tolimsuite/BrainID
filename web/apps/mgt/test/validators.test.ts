import { describe, expect, it } from 'vitest';

import { phoneIsValidFullNumber } from '../src/utils/validators';

describe('phoneIsValidFullNumber', () => {
  it('accepts the +86 prefixed phone returned by the user detail API', () => {
    expect(phoneIsValidFullNumber('+8613100000000')).toBe(true);
  });

  it('accepts other international numbers in E.164 form', () => {
    expect(phoneIsValidFullNumber('+14155552671')).toBe(true);
  });

  it('rejects malformed and missing-region phone values', () => {
    expect(phoneIsValidFullNumber('+86123')).toBe(false);
    expect(phoneIsValidFullNumber('not-a-phone')).toBe(false);
  });
});
