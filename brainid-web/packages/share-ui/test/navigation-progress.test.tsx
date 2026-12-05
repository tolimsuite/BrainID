import { renderToStaticMarkup } from 'react-dom/server';
import { describe, expect, it } from 'vitest';

import { NavigationProgress } from '../src/components/navigation-progress';

describe('NavigationProgress', () => {
  it('renders the top progress bar when active', () => {
    const markup = renderToStaticMarkup(<NavigationProgress active ariaLabel="Loading" />);

    expect(markup).toContain('role="progressbar"');
    expect(markup).toContain('data-slot="navigation-progress"');
    expect(markup).toContain('aria-valuenow="12"');
    expect(markup).toContain('origin-left');
    expect(markup).toContain('bg-primary');
  });

  it('renders nothing while idle', () => {
    const markup = renderToStaticMarkup(<NavigationProgress active={false} />);

    expect(markup).toBe('');
  });
});
