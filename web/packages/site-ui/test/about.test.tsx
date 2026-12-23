import { createI18n } from '@brainid/site-i18n';
import type { I18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { ConfigProvider } from 'antd';
import type { ReactElement } from 'react';
import { afterEach, describe, expect, it } from 'vitest';

import { About } from '../src/components/about';
import { siteUiLocales } from '../src/locales';

function createTestI18n(locale = 'zh-CN'): I18n {
  return createI18n({ defaultLocale: locale, fallbackLocale: 'zh-CN', messages: siteUiLocales });
}

function renderWithI18n(ui: ReactElement, i18n: I18n = createTestI18n()) {
  return render(
    <I18nProvider i18n={i18n}>
      <ConfigProvider theme={{ token: { motion: false } }}>{ui}</ConfigProvider>
    </I18nProvider>
  );
}

function openDialog(): void {
  fireEvent.click(screen.getByRole('button', { name: '关于' }));
}

afterEach(cleanup);

describe('About', () => {
  it('opens the dialog with the product information', () => {
    renderWithI18n(<About version="1.2.3" />);
    openDialog();

    expect(screen.getByRole('dialog')).toBeDefined();
    expect(screen.getByText('项目：BrainID')).toBeDefined();
    expect(screen.getByText('版本：1.2.3')).toBeDefined();
    expect(screen.getByText(/版权所有 © BrainID 2022-\d{4}[.。]\s*保留一切权利。/)).toBeDefined();
    expect(screen.getByText(/BrainID 企业身份与访问管理平台/)).toBeDefined();
  });

  it('renders the English copy for the en-US locale', () => {
    renderWithI18n(<About />, createTestI18n('en-US'));
    fireEvent.click(screen.getByRole('button', { name: 'About' }));

    expect(screen.getByText('Project: BrainID')).toBeDefined();
    expect(screen.getByText(/Copyright © BrainID 2022-\d{4}\. All rights reserved\./)).toBeDefined();
  });

  it('shows the home link only when a url is provided', () => {
    renderWithI18n(<About />);
    openDialog();
    expect(screen.queryByRole('link')).toBeNull();
  });

  it('renders the home link when provided', () => {
    renderWithI18n(<About homeUrl="https://brainid.tolim.cn" />);
    openDialog();

    const link = screen.getByRole('link');
    expect(link.getAttribute('href')).toBe('https://brainid.tolim.cn');
  });

  it('closes the dialog on cancel', async () => {
    renderWithI18n(<About />);
    openDialog();

    fireEvent.click(screen.getByRole('button', { name: 'Close' }));

    await waitFor(() => {
      expect(screen.queryByRole('dialog')).toBeNull();
    });
  });
});
