export type MotionDirection = 'up' | 'down' | 'left' | 'right' | 'none';

export interface MotionOffset {
  x: number;
  y: number;
}

export function getMotionOffset(direction: MotionDirection, distance: number): MotionOffset {
  switch (direction) {
    case 'down':
      return { x: 0, y: -distance };
    case 'left':
      return { x: distance, y: 0 };
    case 'right':
      return { x: -distance, y: 0 };
    case 'none':
      return { x: 0, y: 0 };
    case 'up':
    default:
      return { x: 0, y: distance };
  }
}
