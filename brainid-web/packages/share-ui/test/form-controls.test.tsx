import { renderToStaticMarkup } from 'react-dom/server';
import { describe, expect, it } from 'vitest';

import { Checkbox } from '../src/components/ui/checkbox';
import { Input } from '../src/components/ui/input';
import { Label } from '../src/components/ui/label';

describe('form controls', () => {
  it('renders an input with merged classes', () => {
    const markup = renderToStaticMarkup(<Input aria-label="Username" className="mt-2" />);

    expect(markup).toContain('data-slot="input"');
    expect(markup).toContain('aria-label="Username"');
    expect(markup).toContain('mt-2');
  });

  it('renders a label bound to a control', () => {
    const markup = renderToStaticMarkup(<Label htmlFor="username">Username</Label>);

    expect(markup).toContain('for="username"');
    expect(markup).toContain('Username');
  });

  it('renders a checkbox with the checkbox role', () => {
    const markup = renderToStaticMarkup(<Checkbox aria-label="Remember me" />);

    expect(markup).toContain('role="checkbox"');
    expect(markup).toContain('aria-label="Remember me"');
  });
});
