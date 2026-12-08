import { describe, expect, it } from 'vitest';

import { flattenMessages } from '../src/messages';

describe('flattenMessages', () => {
  it('flattens nested trees', () => {
    expect(flattenMessages({ app: { title: 'BrainID' }, greeting: 'Hello' })).toEqual({
      'app.title': 'BrainID',
      greeting: 'Hello'
    });
  });

  it('applies prefixes', () => {
    expect(flattenMessages({ title: 'BrainID' }, 'app')).toEqual({ 'app.title': 'BrainID' });
  });

  it('returns an empty object for empty input', () => {
    expect(flattenMessages({})).toEqual({});
  });
});
