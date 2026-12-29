import { render } from '@testing-library/react';
import { describe, expect, it } from 'vitest';

import { Cascade } from '../../../src/gsap/components/cascade';
import { SiteMotionProvider } from '../../../src/provider';

describe('Cascade', () => {
  it('renders its children without becoming a layout box', () => {
    const { container } = render(
      <Cascade className="cascade">
        <div>First</div>
        <div>Second</div>
      </Cascade>
    );

    const wrapper = container.querySelector('.cascade') as HTMLElement;
    expect(wrapper.style.display).toBe('contents');
    expect(wrapper.textContent).toBe('FirstSecond');
  });

  it('supports a custom selector for nested sections', () => {
    const { container } = render(
      <SiteMotionProvider preference="reduce">
        <Cascade selector="[data-section]">
          <div>
            <span data-section="true">Section</span>
          </div>
        </Cascade>
      </SiteMotionProvider>
    );

    expect(container.textContent).toBe('Section');
  });
});
