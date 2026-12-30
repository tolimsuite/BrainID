import '@testing-library/jest-dom/vitest';

import { cleanup, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';

import {
  SystemConfigProvider,
  applySystemBranding,
  normalizeSystemBranding,
  useSystemConfig
} from '../src/system-config';
import { SiteThemeProvider } from '../src/theme/provider';
import { useThemeStore } from '../src/theme/theme';

function Probe() {
  const { name, iconUrl, loginSubtitle, themeMode, primaryColor, showFooter } = useSystemConfig();
  return (
    <span>{`${name}|${iconUrl}|${loginSubtitle}|${themeMode}|${primaryColor}|${String(showFooter)}`}</span>
  );
}

afterEach(() => {
  cleanup();
  document.title = '';
  document.head.innerHTML = '';
  document.documentElement.removeAttribute('data-theme');
  window.localStorage.clear();
  useThemeStore.setState({ mode: 'system', explicit: false, primaryColor: '' });
});

describe('SystemConfigProvider', () => {
  it('applies the loaded system name and favicon globally', async () => {
    const link = document.createElement('link');
    link.rel = 'icon';
    link.href = '/ui-assets/BrainID.svg';
    document.head.appendChild(link);
    const loader = vi.fn().mockResolvedValue({
      name: 'Acme ID',
      iconUrl: '/apis/brainid.tolim.cn/v1/system/icon?v=v1'
    });

    render(
      <SystemConfigProvider loader={loader}>
        <Probe />
      </SystemConfigProvider>
    );

    expect(await screen.findByText(/Acme ID/)).toBeDefined();
    await waitFor(() => {
      expect(document.title).toBe('Acme ID');
      expect(document.querySelector('link[rel="icon"]')?.getAttribute('href')).toBe(
        '/apis/brainid.tolim.cn/v1/system/icon?v=v1'
      );
    });
  });

  it('falls back to the default branding when loading fails', async () => {
    applySystemBranding(
      normalizeSystemBranding({ name: 'BrainID', iconUrl: '/ui-assets/BrainID.svg' })
    );
    const loader = vi.fn().mockRejectedValue(new Error('network'));
    render(
      <SystemConfigProvider loader={loader}>
        <Probe />
      </SystemConfigProvider>
    );
    expect(
      await screen.findByText('BrainID|/ui-assets/BrainID.svg||system||true')
    ).toBeDefined();
  });

  it('normalizes UI configuration and rejects unsafe values', () => {
    const normalized = normalizeSystemBranding({
      name: 'Acme',
      iconUrl: '/icon.svg',
      loginSubtitle: '  Acme Portal  ',
      loginBackground: 'ocean',
      primaryColor: '#12345',
      footerText: 'Need help?',
      copyright: '© Acme',
      themeMode: 'auto' as never,
      showFooter: false
    });

    expect(normalized.loginSubtitle).toBe('Acme Portal');
    expect(normalized.loginBackground).toBe('ocean');
    expect(normalized.primaryColor).toBe('');
    expect(normalized.footerText).toBe('Need help?');
    expect(normalized.copyright).toBe('© Acme');
    expect(normalized.themeMode).toBe('system');
    expect(normalized.showFooter).toBe(false);
    expect(normalizeSystemBranding({ loginBackground: 'https://example.com/bg.png' as never }).loginBackground).toBe('default');
  });

  it('applies the configured theme mode when no explicit preference is stored', async () => {
    const loader = vi.fn().mockResolvedValue({
      name: 'Acme ID',
      iconUrl: '/icon.svg',
      themeMode: 'dark',
      primaryColor: '#1a66ff'
    });

    render(
      <SiteThemeProvider>
        <SystemConfigProvider loader={loader}>
          <Probe />
        </SystemConfigProvider>
      </SiteThemeProvider>
    );

    expect(await screen.findByText('Acme ID|/icon.svg||dark|#1a66ff|true')).toBeDefined();
    await waitFor(() => {
      expect(document.documentElement).toHaveAttribute('data-theme', 'dark');
    });
    expect(document.documentElement.style.getPropertyValue('--brainid-accent')).toBe('#1a66ff');
  });

  it('keeps an explicit user theme choice over the configured theme mode', async () => {
    useThemeStore.setState({ mode: 'light', explicit: true });
    const loader = vi.fn().mockResolvedValue({
      name: 'Acme ID',
      iconUrl: '/icon.svg',
      themeMode: 'dark'
    });

    render(
      <SiteThemeProvider>
        <SystemConfigProvider loader={loader}>
          <Probe />
        </SystemConfigProvider>
      </SiteThemeProvider>
    );

    await screen.findByText('Acme ID|/icon.svg||dark||true');
    await waitFor(() => {
      expect(document.documentElement).toHaveAttribute('data-theme', 'light');
    });
    expect(useThemeStore.getState().mode).toBe('light');
  });
});
