import { cleanup, render } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';

import { Banner } from '../src/components/banner';

afterEach(cleanup);

describe('Banner', () => {
  it('renders the banner strip with its content', () => {
    const { container, getByText } = render(
      <Banner>
        <span>Announcement</span>
      </Banner>
    );

    expect(container.querySelector('.ant-alert-banner')).not.toBeNull();
    expect(getByText('Announcement')).toBeDefined();
  });

  it('renders the content statically by default', () => {
    const { container } = render(
      <Banner>
        <span>Announcement</span>
      </Banner>
    );

    expect(container.querySelector('.rfm-marquee-container')).toBeNull();
  });

  it('scrolls the content when play is enabled', () => {
    const { container, getAllByText } = render(
      <Banner play>
        <span>Announcement</span>
      </Banner>
    );

    expect(container.querySelector('.rfm-marquee-container')).not.toBeNull();
    // Marquee renders the content twice for a seamless loop.
    expect(getAllByText('Announcement').length).toBeGreaterThan(0);
  });

  it('applies the striped background to the alert', () => {
    const { container } = render(<Banner>content</Banner>);

    const alert = container.querySelector<HTMLElement>('.ant-alert-banner');
    expect(alert?.style.background).toContain('repeating-linear-gradient');
  });
});
