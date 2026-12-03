import { renderToStaticMarkup } from 'react-dom/server';
import { describe, expect, it } from 'vitest';

import { Button } from '../src/components/ui/button';

describe('Button', () => {
  it('renders the default variant and size', () => {
    const markup = renderToStaticMarkup(<Button>Save</Button>);

    expect(markup).toContain('data-slot="button"');
    expect(markup).toContain('bg-primary');
    expect(markup).toContain('h-9');
  });

  it('applies the requested variant, size, and custom class', () => {
    const markup = renderToStaticMarkup(
      <Button variant="outline" size="sm" className="w-full">
        Cancel
      </Button>
    );

    expect(markup).toContain('border');
    expect(markup).toContain('h-8');
    expect(markup).toContain('w-full');
  });

  it('renders the child element when asChild is set', () => {
    const markup = renderToStaticMarkup(
      <Button asChild>
        <a href="/dashboard">Dashboard</a>
      </Button>
    );

    expect(markup).toContain('<a');
    expect(markup).toContain('href="/dashboard"');
    expect(markup).not.toContain('<button');
  });
});
