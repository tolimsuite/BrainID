import { describe, expect, it } from 'vitest';

import { isEmailOrValidPhone } from '../src/modules/login/model';
import { emailValidator } from '../src/utils/validators';

describe('emailValidator', () => {
  it('accepts the same RFC-style addresses as the backend validator', () => {
    expect(emailValidator("o'brien@example.com")).toBe(true);
    expect(emailValidator('a.b+c@sub.example.co.uk')).toBe(true);
  });

  it('rejects malformed addresses', () => {
    expect(emailValidator('alice@example')).toBe(false);
    expect(emailValidator('alice@-example.com')).toBe(false);
    expect(emailValidator(' not-an-email ')).toBe(false);
  });

  it('treats an RFC-style address as an email recipient', () => {
    expect(isEmailOrValidPhone("o'brien@example.com")).toBe(true);
  });
});
