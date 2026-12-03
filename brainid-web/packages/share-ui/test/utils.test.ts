import { describe, expect, it } from 'vitest';

import { cn } from '../src/lib/utils';

describe('cn', () => {
  it('keeps the last conflicting utility', () => {
    expect(cn('px-2', 'px-4')).toBe('px-4');
  });

  it('drops falsy values and keeps conditional classes', () => {
    expect(cn('text-sm', { hidden: false, 'font-medium': true }, undefined)).toBe(
      'text-sm font-medium'
    );
  });
});
