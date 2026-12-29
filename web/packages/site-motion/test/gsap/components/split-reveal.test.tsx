import { render, waitFor } from '@testing-library/react';
import { describe, expect, it } from 'vitest';

import { SplitReveal } from '../../../src/gsap/components/split-reveal';
import { SiteMotionProvider } from '../../../src/provider';

describe('SplitReveal', () => {
  it('keeps the text content while splitting words for animation', async () => {
    const { container } = render(
      <SplitReveal className="split" by="words">
        Hello motion
      </SplitReveal>
    );

    await waitFor(() => {
      expect(container.querySelectorAll('.split span div')).toHaveLength(2);
    });
    const words = Array.from(container.querySelectorAll('.split span div')).map(
      (node) => node.textContent
    );
    expect(words).toEqual(['Hello', 'motion']);
    expect(container.querySelector('[aria-label="Hello motion"]')).not.toBeNull();
  });

  it('renders the original text in its final state when motion is reduced', () => {
    const { container } = render(
      <SiteMotionProvider preference="reduce">
        <SplitReveal className="split" by="chars">
          Hello motion
        </SplitReveal>
      </SiteMotionProvider>
    );

    const element = container.querySelector('.split') as HTMLElement;
    expect(element.textContent).toBe('Hello motion');
    expect(element.querySelectorAll('span')).toHaveLength(1);
  });
});
