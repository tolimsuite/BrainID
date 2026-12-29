import { render } from '@testing-library/react';
import { describe, expect, it } from 'vitest';

import { HoverLift } from '../../src/components/hover-lift';

describe('HoverLift', () => {
  it('renders its content with the supplied class', () => {
    const { container } = render(
      <HoverLift className="lift">
        <button type="button">Action</button>
      </HoverLift>
    );

    const element = container.querySelector('.lift');
    expect(element?.textContent).toBe('Action');
    expect(element?.querySelector('button')).not.toBeNull();
  });
});
