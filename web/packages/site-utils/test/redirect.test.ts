import { describe, expect, it } from 'vitest';

import { sanitizeRedirectPath } from '../src/redirect';

describe('sanitizeRedirectPath', () => {
  it('keeps internal paths with query and hash', () => {
    expect(sanitizeRedirectPath('/account?tab=security#top')).toBe('/account?tab=security#top');
  });

  it('rejects stringified null values', () => {
    expect(sanitizeRedirectPath('null')).toBeUndefined();
    expect(sanitizeRedirectPath('NULL')).toBeUndefined();
    expect(sanitizeRedirectPath('undefined')).toBeUndefined();
  });

  it('rejects protocol-relative and backslash targets', () => {
    expect(sanitizeRedirectPath('//evil.example')).toBeUndefined();
    expect(sanitizeRedirectPath('/\\evil.example')).toBeUndefined();
  });

  it('rejects external urls', () => {
    expect(sanitizeRedirectPath('https://evil.example')).toBeUndefined();
  });

  it('rejects blank values', () => {
    expect(sanitizeRedirectPath()).toBeUndefined();
    expect(sanitizeRedirectPath('   ')).toBeUndefined();
  });
});
