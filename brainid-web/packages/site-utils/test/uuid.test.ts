import { describe, expect, it } from 'vitest';

import { generateUuid } from '../src/uuid';

const UUID_V4 = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;

describe('generateUuid', () => {
  it('generates a v4 uuid', () => {
    expect(generateUuid()).toMatch(UUID_V4);
  });

  it('generates unique values', () => {
    expect(generateUuid()).not.toBe(generateUuid());
  });
});
