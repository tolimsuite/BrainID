import { describe, expect, it } from 'vitest';

import { flattenMessages } from '../src/messages';

describe('flattenMessages', () => {
  it('flattens nested trees into dot-separated keys', () => {
    expect(flattenMessages({ app: { title: 'BrainID' }, plain: 'x' })).toEqual({
      'app.title': 'BrainID',
      plain: 'x'
    });
  });

  it('handles deep nesting', () => {
    expect(flattenMessages({ a: { b: { c: { d: 'deep' } } } })).toEqual({ 'a.b.c.d': 'deep' });
  });

  it('returns an empty object for an empty tree', () => {
    expect(flattenMessages({})).toEqual({});
  });
});
