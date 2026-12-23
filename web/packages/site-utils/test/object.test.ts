import { describe, expect, it } from 'vitest';

import { omit } from '../src/object';

describe('omit', () => {
  it('omits the listed keys', () => {
    const source = { type: 'grey', message: 'Hint', closable: true };

    expect(omit(source, 'type')).toEqual({ message: 'Hint', closable: true });
  });

  it('omits multiple keys', () => {
    const source = { a: 1, b: 2, c: 3 };

    expect(omit(source, 'a', 'c')).toEqual({ b: 2 });
  });

  it('does not mutate the source object', () => {
    const source = { a: 1, b: 2 };

    omit(source, 'a');

    expect(source).toEqual({ a: 1, b: 2 });
  });

  it('returns a copy even when nothing is omitted', () => {
    const source = { a: 1 };

    const result = omit(source);

    expect(result).toEqual(source);
    expect(result).not.toBe(source);
  });
});
