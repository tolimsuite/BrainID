import { render } from '@testing-library/react';
import { describe, expect, it } from 'vitest';

import { Fade } from '../../src/components/fade';
import { SiteMotionProvider } from '../../src/provider';

describe('Fade', () => {
  it('mounts and removes its content with the show flag', () => {
    const { container, rerender } = render(
      <SiteMotionProvider preference="reduce">
        <Fade show={false}>
          <span>Visible</span>
        </Fade>
      </SiteMotionProvider>
    );
    expect(container.textContent).toBe('');

    rerender(
      <SiteMotionProvider preference="reduce">
        <Fade show>
          <span>Visible</span>
        </Fade>
      </SiteMotionProvider>
    );
    expect(container.textContent).toBe('Visible');

    rerender(
      <SiteMotionProvider preference="reduce">
        <Fade show={false}>
          <span>Visible</span>
        </Fade>
      </SiteMotionProvider>
    );
    expect(container.textContent).toBe('');
  });
});
