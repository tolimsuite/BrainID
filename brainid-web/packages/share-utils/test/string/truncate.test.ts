import { describe, expect, it } from 'vitest';

import { truncate } from '../../src/string/truncate';

describe('truncate', () => {
  it('keeps values within the limit', () => {
    expect(truncate('hello', 10)).toBe('hello');
  });

  it('truncates values with a suffix', () => {
    expect(truncate('hello world', 8)).toBe('hello...');
  });

  it('handles small and empty limits', () => {
    expect(truncate('hello', 0)).toBe('');
    expect(truncate('hello', 2)).toBe('he');
  });
});
