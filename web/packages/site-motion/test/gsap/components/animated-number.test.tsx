import { render, waitFor } from '@testing-library/react';
import { describe, expect, it } from 'vitest';

import { AnimatedNumber } from '../../../src/gsap/components/animated-number';
import { SiteMotionProvider } from '../../../src/provider';

describe('AnimatedNumber', () => {
  it('formats the final value immediately when motion is reduced', () => {
    const { container } = render(
      <SiteMotionProvider preference="reduce">
        <AnimatedNumber
          value={1234.5}
          decimals={2}
          locale="en-US"
          prefix="$"
          suffix=" USD"
        />
      </SiteMotionProvider>
    );

    expect(container.textContent).toBe('$1,234.50 USD');
  });

  it('lands on the new value after the value changes', async () => {
    const { container, rerender } = render(
      <AnimatedNumber value={10} duration={0.01} />
    );

    rerender(<AnimatedNumber value={20} duration={0.01} />);

    await waitFor(() => {
      expect(container.textContent).toBe('20');
    });
  });

  it('supports a custom formatter', () => {
    const { container } = render(
      <SiteMotionProvider preference="reduce">
        <AnimatedNumber value={7} format={(next) => `${next} days`} />
      </SiteMotionProvider>
    );

    expect(container.textContent).toBe('7 days');
  });
});
