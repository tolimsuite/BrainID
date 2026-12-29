import { render } from '@testing-library/react';
import { describe, expect, it } from 'vitest';

import { SiteMotionProvider } from '../../src/provider';
import { Reveal } from '../../src/components/reveal';

describe('Reveal', () => {
  it('renders its content with the supplied class', () => {
    const { container } = render(
      <Reveal className="reveal-target">
        <p>Content</p>
      </Reveal>
    );

    const element = container.querySelector('.reveal-target');
    expect(element).not.toBeNull();
    expect(element?.textContent).toBe('Content');
  });

  it('skips the enter offset when motion is reduced', () => {
    const { container } = render(
      <SiteMotionProvider preference="reduce">
        <Reveal delay={0.5}>
          <p>Reduced</p>
        </Reveal>
      </SiteMotionProvider>
    );

    const element = container.firstElementChild as HTMLElement;
    expect(element.style.opacity).toBe('1');
    expect(element.style.transform).not.toContain('translateY');
  });
});
