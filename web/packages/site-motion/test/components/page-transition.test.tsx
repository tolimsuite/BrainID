import { render } from '@testing-library/react';
import { describe, expect, it } from 'vitest';

import { PageTransition } from '../../src/components/page-transition';
import { SiteMotionProvider } from '../../src/provider';

describe('PageTransition', () => {
  it('remounts when the transition key changes', () => {
    const { container, rerender } = render(
      <PageTransition transitionKey="first">
        <span>First</span>
      </PageTransition>
    );
    const first = container.firstElementChild;

    rerender(
      <PageTransition transitionKey="second">
        <span>Second</span>
      </PageTransition>
    );

    expect(container.firstElementChild).not.toBe(first);
    expect(container.textContent).toBe('Second');
  });

  it('renders the final state immediately with reduced motion', () => {
    const { container } = render(
      <SiteMotionProvider preference="reduce">
        <PageTransition transitionKey="page" className="page">
          <span>Page</span>
        </PageTransition>
      </SiteMotionProvider>
    );

    const element = container.firstElementChild as HTMLElement;
    expect(element.style.opacity).toBe('1');
    expect(element.style.transform).not.toContain('translateY');
  });
});
