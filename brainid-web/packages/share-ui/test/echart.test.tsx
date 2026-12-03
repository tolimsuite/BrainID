import { renderToStaticMarkup } from 'react-dom/server';
import { describe, expect, it } from 'vitest';

import { EChart } from '../src/components/charts/echart';

describe('EChart', () => {
  it('renders an accessible chart container with merged classes', () => {
    const markup = renderToStaticMarkup(
      <EChart option={{}} ariaLabel="Traffic" className="h-80" />
    );

    expect(markup).toContain('role="img"');
    expect(markup).toContain('aria-label="Traffic"');
    expect(markup).toContain('h-80');
    expect(markup).not.toContain('h-64');
  });
});
