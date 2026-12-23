import { cleanup, render, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';

import { ICON_LIST, IconFont } from '../src/components/icon-font';

function removeSprite(): void {
  document.getElementById('__brainid_iconfont__')?.remove();
}

afterEach(() => {
  cleanup();
  removeSprite();
});

describe('IconFont', () => {
  it('renders an svg referencing the named symbol', () => {
    const { container } = render(<IconFont name="icon-github" />);

    const svg = container.querySelector('svg');
    expect(svg?.getAttribute('aria-hidden')).toBe('true');
    expect(svg?.getAttribute('class')).toContain('brainid-icon');

    const use = svg?.querySelector('use');
    const href = use?.getAttribute('xlink:href') ?? use?.getAttribute('href');
    expect(href).toBe('#icon-github');
  });

  it('lets a custom className replace the generated one', () => {
    const { container } = render(<IconFont name="icon-github" className="custom-icon" />);

    expect(container.querySelector('svg')?.getAttribute('class')).toBe('custom-icon');
  });

  it('injects the sprite on first render', async () => {
    render(<IconFont name="icon-dingtalk" />);

    await waitFor(() => {
      const container = document.getElementById('__brainid_iconfont__');
      expect(container).not.toBeNull();
      expect(container?.querySelector('#icon-dingtalk')).not.toBeNull();
    });
  });

  it('exposes the provider icon registry', () => {
    expect(Object.keys(ICON_LIST)).toEqual(
      expect.arrayContaining(['password', 'dingtalk', 'feishu', 'app_jwt', 'oidc', 'app_form'])
    );
  });
});
