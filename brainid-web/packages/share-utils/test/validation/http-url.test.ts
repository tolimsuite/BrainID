import { describe, expect, it } from 'vitest';

import { isHttpUrl } from '../../src/validation/http-url';

describe('isHttpUrl', () => {
  it('accepts http and https urls', () => {
    expect(isHttpUrl('https://example.com')).toBe(true);
    expect(isHttpUrl('http://localhost:4200')).toBe(true);
  });

  it('rejects other schemes and invalid values', () => {
    expect(isHttpUrl('ftp://example.com')).toBe(false);
    expect(isHttpUrl('javascript:alert(1)')).toBe(false);
    expect(isHttpUrl('not a url')).toBe(false);
  });
});
