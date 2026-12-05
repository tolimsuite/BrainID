import { renderToStaticMarkup } from 'react-dom/server';
import { describe, expect, it } from 'vitest';

import { StatusBadge } from '../src/components/status-badge';
import { PasswordInput } from '../src/components/password-input';

describe('PasswordInput', () => {
  it('renders a masked input with an accessible visibility toggle', () => {
    const markup = renderToStaticMarkup(
      <PasswordInput
        id="password"
        showPasswordLabel="Show password"
        hidePasswordLabel="Hide password"
      />
    );

    expect(markup).toContain('type="password"');
    expect(markup).toContain('aria-label="Show password"');
    expect(markup).toContain('aria-pressed="false"');
  });
});

describe('StatusBadge', () => {
  it('renders the requested semantic tone', () => {
    const markup = renderToStaticMarkup(<StatusBadge tone="success">Enabled</StatusBadge>);

    expect(markup).toContain('data-tone="success"');
    expect(markup).toContain('text-success');
    expect(markup).toContain('Enabled');
  });
});
