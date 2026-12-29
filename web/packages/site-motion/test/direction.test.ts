import { describe, expect, it } from 'vitest';

import { getMotionOffset } from '../src/direction';

describe('getMotionOffset', () => {
  it('maps each direction to a transform offset', () => {
    expect(getMotionOffset('up', 8)).toEqual({ x: 0, y: 8 });
    expect(getMotionOffset('down', 8)).toEqual({ x: 0, y: -8 });
    expect(getMotionOffset('left', 8)).toEqual({ x: 8, y: 0 });
    expect(getMotionOffset('right', 8)).toEqual({ x: -8, y: 0 });
    expect(getMotionOffset('none', 8)).toEqual({ x: 0, y: 0 });
  });
});
