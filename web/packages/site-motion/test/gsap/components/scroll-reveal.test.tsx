import { render } from '@testing-library/react';
import { describe, expect, it } from 'vitest';

import { ScrollReveal } from '../../../src/gsap/components/scroll-reveal';
import { SiteMotionProvider } from '../../../src/provider';

describe('ScrollReveal', () => {
  it('renders its content with the supplied class', () => {
    const { container } = render(
      <ScrollReveal className="scroll">
        <span>Content</span>
      </ScrollReveal>
    );

    expect(container.querySelector('.scroll')?.textContent).toBe('Content');
  });

  it('leaves the element in its final state when motion is reduced', () => {
    const { container } = render(
      <SiteMotionProvider preference="reduce">
        <ScrollReveal className="scroll">
          <span>Content</span>
        </ScrollReveal>
      </SiteMotionProvider>
    );

    const element = container.querySelector('.scroll') as HTMLElement;
    expect(element.style.opacity === '' || element.style.opacity === '1').toBe(true);
    expect(element.style.transform).toBe('');
  });
});
