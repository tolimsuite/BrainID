import { render } from '@testing-library/react';
import { describe, expect, it } from 'vitest';

import { AmbientGlow } from '../../src/components/ambient-glow';
import { SiteMotionProvider } from '../../src/provider';

describe('AmbientGlow', () => {
  it('renders a decorative layer with the themed gradient', () => {
    const { container } = render(<AmbientGlow className="glow" fixed />);

    const element = container.querySelector('.glow') as HTMLElement;
    expect(element.getAttribute('aria-hidden')).toBe('true');
    expect(element.style.position).toBe('fixed');
    expect(element.style.background).toContain('var(--brainid-accent)');
  });

  it('uses the static opacity when motion is reduced', () => {
    const { container } = render(
      <SiteMotionProvider preference="reduce">
        <AmbientGlow />
      </SiteMotionProvider>
    );

    const element = container.firstElementChild as HTMLElement;
    expect(element.style.opacity).toBe('0.62');
    expect(element.style.position).toBe('absolute');
  });
});
