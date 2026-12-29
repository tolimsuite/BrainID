import { render } from '@testing-library/react';
import { describe, expect, it } from 'vitest';

import { Parallax } from '../../../src/gsap/components/parallax';
import { SiteMotionProvider } from '../../../src/provider';

describe('Parallax', () => {
  it('renders its content with the supplied class', () => {
    const { container } = render(
      <Parallax className="parallax" distance={32}>
        <span>Content</span>
      </Parallax>
    );

    expect(container.querySelector('.parallax')?.textContent).toBe('Content');
  });

  it('does not apply a transform when motion is reduced', () => {
    const { container } = render(
      <SiteMotionProvider preference="reduce">
        <Parallax className="parallax">
          <span>Content</span>
        </Parallax>
      </SiteMotionProvider>
    );

    const element = container.querySelector('.parallax') as HTMLElement;
    expect(element.style.transform).toBe('');
  });
});
