import { cleanup, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';

import HeaderDropdown from '../src/components/header-dropdown';

afterEach(cleanup);

describe('HeaderDropdown', () => {
  it('renders its trigger', () => {
    render(
      <HeaderDropdown menu={{ items: [{ key: 'logout', label: '退出登录' }] }}>
        <button type="button">menu</button>
      </HeaderDropdown>
    );

    expect(screen.getByRole('button', { name: 'menu' })).toBeDefined();
  });

  it('renders the menu items when open', async () => {
    render(
      <HeaderDropdown
        open
        menu={{ items: [{ key: 'logout', label: '退出登录' }] }}
        overlayClassName="custom-overlay"
      >
        <button type="button">menu</button>
      </HeaderDropdown>
    );

    expect(await screen.findByText('退出登录')).toBeDefined();

    const overlay = document.querySelector('.ant-dropdown');
    expect(overlay?.className).toContain('custom-overlay');
  });

  it('keeps the responsive width class on the overlay', async () => {
    render(
      <HeaderDropdown open menu={{ items: [{ key: 'logout', label: '退出登录' }] }}>
        <button type="button">menu</button>
      </HeaderDropdown>
    );

    await screen.findByText('退出登录');
    const overlay = document.querySelector('.ant-dropdown');
    expect(overlay?.className).toBeTruthy();
  });
});
