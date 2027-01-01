import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { App } from 'antd';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import GeoIp from '../src/modules/setting/geoip';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

const mocks = vi.hoisted(() => ({
  getGeoIpConfig: vi.fn(),
  saveGeoIpConfig: vi.fn(),
  disableGeoIpConfig: vi.fn()
}));

vi.mock('../src/modules/setting/geoip/service', () => ({
  getGeoIpConfig: mocks.getGeoIpConfig,
  saveGeoIpConfig: mocks.saveGeoIpConfig,
  disableGeoIpConfig: mocks.disableGeoIpConfig
}));

function createTestI18n() {
  return createI18n({
    defaultLocale: 'zh-CN',
    fallbackLocale: 'en-US',
    messages: { 'zh-CN': zhCN, 'en-US': enUS }
  });
}

function renderPage() {
  return render(
    <I18nProvider i18n={createTestI18n()}>
      <App>
        <GeoIp />
      </App>
    </I18nProvider>
  );
}

beforeEach(() => {
  mocks.getGeoIpConfig.mockResolvedValue({
    enabled: true,
    provider: 'default',
    config: {}
  });
  mocks.saveGeoIpConfig.mockResolvedValue({ success: true, result: true });
  mocks.disableGeoIpConfig.mockResolvedValue({ success: true, result: true });
});

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
  vi.clearAllMocks();
});

describe('GeoIpPage', () => {
  it('renders the provider selection with the system default provider', async () => {
    renderPage();

    expect(await screen.findByText('IP地理库')).toBeDefined();
    expect(await screen.findByText('提供商')).toBeDefined();
    expect(await screen.findByText('系统默认')).toBeDefined();
    expect(screen.getByText('MaxMind')).toBeDefined();
    await waitFor(() => {
      expect(mocks.getGeoIpConfig).toHaveBeenCalled();
    });
  });

  it('shows the MaxMind license key field when MaxMind is selected', async () => {
    renderPage();

    fireEvent.click(await screen.findByText('MaxMind'));

    expect(await screen.findByText('注册码')).toBeDefined();
    expect(screen.getByRole('button', { name: /提\s?交/ })).toBeDefined();
  });

  it('saves the MaxMind configuration', async () => {
    renderPage();

    fireEvent.click(await screen.findByText('MaxMind'));
    const input = await screen.findByPlaceholderText('已保存，留空或保持掩码表示不修改');
    fireEvent.change(input, { target: { value: 'maxmind-license-key' } });
    fireEvent.click(screen.getByRole('button', { name: /提\s?交/ }));

    await waitFor(() => {
      expect(mocks.saveGeoIpConfig).toHaveBeenCalledWith({
        provider: 'maxmind',
        config: { sessionKey: 'maxmind-license-key' }
      });
    });
  });

  it('disables geolocation and refreshes when the system default provider is saved', async () => {
    mocks.getGeoIpConfig.mockResolvedValue({ enabled: false });
    renderPage();

    expect(await screen.findByText('系统默认')).toBeDefined();
    fireEvent.click(await screen.findByRole('button', { name: /提\s?交/ }));

    await waitFor(() => {
      expect(mocks.disableGeoIpConfig).toHaveBeenCalledTimes(1);
    });
    expect(mocks.saveGeoIpConfig).not.toHaveBeenCalled();
    await waitFor(() => {
      expect(mocks.getGeoIpConfig).toHaveBeenCalledTimes(2);
    });
  });
});
