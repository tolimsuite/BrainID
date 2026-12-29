import { fireEvent, render, waitFor } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';

import { Magnetic } from '../../../src/gsap/components/magnetic';
import { SiteMotionProvider } from '../../../src/provider';

describe('Magnetic', () => {
  it('renders its content and ignores pointer movement with reduced motion', () => {
    const { container } = render(
      <SiteMotionProvider preference="reduce">
        <Magnetic className="magnetic">
          <button type="button">Action</button>
        </Magnetic>
      </SiteMotionProvider>
    );

    const element = container.querySelector('.magnetic') as HTMLElement;
    vi.spyOn(element, 'getBoundingClientRect').mockReturnValue({
      x: 0,
      y: 0,
      left: 0,
      top: 0,
      right: 100,
      bottom: 100,
      width: 100,
      height: 100,
      toJSON: () => ({})
    });

    fireEvent.pointerMove(element, { clientX: 80, clientY: 20 });

    expect(element.style.transform).toBe('');
  });

  it('follows the pointer when motion is allowed', async () => {
    const { container } = render(
      <Magnetic className="magnetic">
        <button type="button">Action</button>
      </Magnetic>
    );

    const element = container.querySelector('.magnetic') as HTMLElement;
    vi.spyOn(element, 'getBoundingClientRect').mockReturnValue({
      x: 0,
      y: 0,
      left: 0,
      top: 0,
      right: 100,
      bottom: 100,
      width: 100,
      height: 100,
      toJSON: () => ({})
    });

    fireEvent.pointerMove(element, { clientX: 80, clientY: 20 });

    await waitFor(() => {
      expect(element.style.transform).not.toBe('');
    });
  });
});
