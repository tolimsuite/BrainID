import { render } from '@testing-library/react';
import { describe, expect, it } from 'vitest';

import { Stagger, StaggerItem } from '../../src/components/stagger';
import { SiteMotionProvider } from '../../src/provider';

describe('Stagger', () => {
  it('renders each staggered item', () => {
    const { container } = render(
      <Stagger className="list">
        <StaggerItem className="item">One</StaggerItem>
        <StaggerItem className="item">Two</StaggerItem>
      </Stagger>
    );

    expect(container.querySelectorAll('.item')).toHaveLength(2);
    expect(container.textContent).toBe('OneTwo');
  });

  it('marks items visible immediately when motion is reduced', () => {
    const { container } = render(
      <SiteMotionProvider preference="reduce">
        <Stagger>
          <StaggerItem className="item">Item</StaggerItem>
        </Stagger>
      </SiteMotionProvider>
    );

    const item = container.querySelector('.item') as HTMLElement;
    expect(item).not.toBeNull();
    expect(item.style.opacity === '' || item.style.opacity === '1').toBe(true);
  });
});
