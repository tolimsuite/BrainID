import { describe, expect, it } from 'vitest';

import { createActionFilter } from '../src/action-filter';

describe('createActionFilter', () => {
  it('matches a single granted action', () => {
    const filter = createActionFilter(['user:create', 'user:delete']);

    expect(filter('user:create')).toBe(true);
    expect(filter('user:update')).toBe(false);
  });

  it('matches when any requested action is granted', () => {
    const filter = createActionFilter(['user:create']);

    expect(filter(['user:update', 'user:create'])).toBe(true);
    expect(filter(['user:update', 'user:delete'])).toBe(false);
  });

  it('denies everything without granted actions', () => {
    const filter = createActionFilter([]);

    expect(filter('user:create')).toBe(false);
    expect(filter(['user:create'])).toBe(false);
  });
});
