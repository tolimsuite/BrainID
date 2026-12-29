import { render, screen } from '@testing-library/react';
import type { ReactElement } from 'react';
import { describe, expect, it } from 'vitest';

import { SiteMotionProvider, useReducedMotion } from '../src/provider';

function MotionProbe(): ReactElement {
  const reduced = useReducedMotion();
  return <span>{reduced ? 'reduced' : 'full'}</span>;
}

describe('SiteMotionProvider', () => {
  it('forces reduced motion when asked', () => {
    render(
      <SiteMotionProvider preference="reduce">
        <MotionProbe />
      </SiteMotionProvider>
    );

    expect(screen.getByText('reduced')).toBeTruthy();
  });

  it('forces full motion when asked', () => {
    render(
      <SiteMotionProvider preference="no-preference">
        <MotionProbe />
      </SiteMotionProvider>
    );

    expect(screen.getByText('full')).toBeTruthy();
  });
});
