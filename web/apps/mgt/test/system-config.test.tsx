import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { App } from 'antd';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import System from '../src/modules/setting/system';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

const mocks = vi.hoisted(() => ({
  getSystemConfig: vi.fn(),
  saveSystemConfig: vi.fn(),
  restoreSystemDefaults: vi.fn(),
  refreshSystemConfigCache: vi.fn(),
  getSystemUiConfig: vi.fn(),
  saveSystemUiConfig: vi.fn(),
  restoreSystemUiDefaults: vi.fn()
}));

vi.mock('../src/modules/setting/system/service', () => ({
  getSystemConfig: mocks.getSystemConfig,
  saveSystemConfig: mocks.saveSystemConfig,
  restoreSystemDefaults: mocks.restoreSystemDefaults,
  refreshSystemConfigCache: mocks.refreshSystemConfigCache,
  getSystemUiConfig: mocks.getSystemUiConfig,
  saveSystemUiConfig: mocks.saveSystemUiConfig,
  restoreSystemUiDefaults: mocks.restoreSystemUiDefaults
}));

function renderPage() {
  const i18n = createI18n({
    defaultLocale: 'zh-CN',
    fallbackLocale: 'en-US',
    messages: { 'zh-CN': zhCN, 'en-US': enUS }
  });
  return render(
    <I18nProvider i18n={i18n}>
      <App>
        <System />
      </App>
    </I18nProvider>
  );
}

const DEFAULT_UI_RESULT = {
  loginSubtitle: '一个身份，连接每一次访问',
  loginBackground: 'default',
  primaryColor: '#ff7f16',
  footerText: '如遇登录问题，请联系系统管理员。',
  copyright: '© BrainID 保留所有权利',
  themeMode: 'system',
  showFooter: true
};

beforeEach(() => {
  mocks.getSystemConfig.mockResolvedValue({
    name: 'BrainID',
    iconUrl: '/ui-assets/BrainID.svg',
    defaultName: 'BrainID',
    defaultIconUrl: '/ui-assets/BrainID.svg',
    usingDefaultIcon: true
  });
  mocks.saveSystemConfig.mockResolvedValue({ success: true, result: true });
  mocks.restoreSystemDefaults.mockResolvedValue({ success: true, result: true });
  mocks.refreshSystemConfigCache.mockResolvedValue({ success: true, result: true });
  mocks.getSystemUiConfig.mockResolvedValue(DEFAULT_UI_RESULT);
  mocks.saveSystemUiConfig.mockResolvedValue({ success: true, result: true });
  mocks.restoreSystemUiDefaults.mockResolvedValue({ success: true, result: true });
});

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
  vi.clearAllMocks();
});

describe('Interface configuration page', () => {
  it('loads defaults, preset choices and saves brand and appearance together without a reset button', async () => {
    const { container } = renderPage();

    expect(
      await screen.findByText('配置全局生效的品牌名称、图标、登录页与主题外观。')
    ).toBeDefined();
    expect(container.querySelectorAll('.ant-pro-card')).toHaveLength(1);
    const nameInput = (await screen.findByPlaceholderText('请输入系统名称')) as HTMLInputElement;
    expect(nameInput.value).toBe('BrainID');
    const subtitleInput = screen.getByPlaceholderText(
      '请输入登录页副标题'
    ) as HTMLInputElement;
    await waitFor(() => {
      expect(subtitleInput.value).toBe('一个身份，连接每一次访问');
    });
    expect(screen.queryByText('登录页标题')).toBeNull();
    expect(screen.queryByText('登录页 Logo 地址')).toBeNull();
    expect(screen.queryByText('登录页背景图地址')).toBeNull();
    expect(screen.getByText('登录页背景')).toBeDefined();
    expect(screen.getByText('全局主题色')).toBeDefined();
    expect(screen.getAllByText('品牌视频').length).toBeGreaterThan(0);
    expect(screen.getAllByText('暖橙').length).toBeGreaterThan(0);
    expect(screen.queryByRole('button', { name: /重\s?置/ })).toBeNull();
    expect(screen.getAllByRole('button', { name: /保\s?存/ })).toHaveLength(1);

    fireEvent.change(nameInput, { target: { value: 'Acme ID' } });
    fireEvent.change(subtitleInput, { target: { value: 'Welcome to Acme' } });
    fireEvent.change(screen.getByPlaceholderText('请输入页脚文案'), {
      target: { value: 'Custom footer' }
    });
    fireEvent.click(screen.getByRole('button', { name: /保\s?存/ }));

    await waitFor(() => {
      expect(mocks.saveSystemConfig).toHaveBeenCalledWith(
        expect.objectContaining({ name: 'Acme ID' })
      );
      expect(mocks.saveSystemUiConfig).toHaveBeenCalledWith(
        expect.objectContaining({
          loginSubtitle: 'Welcome to Acme',
          loginBackground: 'default',
          primaryColor: '#ff7f16',
          footerText: 'Custom footer',
          copyright: '© BrainID 保留所有权利',
          themeMode: 'system',
          showFooter: true
        })
      );
    });
    const uiRequest = mocks.saveSystemUiConfig.mock.calls[0][0] as Record<string, unknown>;
    expect(uiRequest).not.toHaveProperty('loginTitle');
    expect(uiRequest).not.toHaveProperty('loginLogoUrl');
  });

  it('rejects HTML tags in the system name', async () => {
    renderPage();

    const nameInput = (await screen.findByPlaceholderText('请输入系统名称')) as HTMLInputElement;
    fireEvent.change(nameInput, { target: { value: '<script>x</script>' } });
    fireEvent.click(screen.getByRole('button', { name: /保\s?存/ }));

    expect(await screen.findByText('系统名称不能包含 HTML 标签或控制字符')).toBeDefined();
    expect(mocks.saveSystemConfig).not.toHaveBeenCalled();
    expect(mocks.saveSystemUiConfig).not.toHaveBeenCalled();
  });

  it('restores brand and appearance defaults with one confirmation', async () => {
    renderPage();

    fireEvent.click(await screen.findByRole('button', { name: /刷新缓存/ }));
    await waitFor(() => {
      expect(mocks.refreshSystemConfigCache).toHaveBeenCalled();
    });

    fireEvent.click(screen.getByRole('button', { name: '恢复默认' }));
    const confirm = await screen.findByRole('button', { name: /确\s?认/ });
    fireEvent.click(confirm);
    await waitFor(() => {
      expect(mocks.restoreSystemDefaults).toHaveBeenCalled();
      expect(mocks.restoreSystemUiDefaults).toHaveBeenCalled();
    });
  });

  it('selects background and global theme color from provided presets', async () => {
    mocks.getSystemUiConfig.mockResolvedValue({
      ...DEFAULT_UI_RESULT,
      loginBackground: 'ocean',
      primaryColor: '#8c6ab2'
    });
    renderPage();

    const nightRadio = (await screen.findByRole('radio', { name: /夜幕星河/ })) as HTMLInputElement;
    const roseRadio = screen.getByRole('radio', { name: /玫红/ }) as HTMLInputElement;
    await waitFor(() => {
      expect(nightRadio).toBeDefined();
      expect(roseRadio).toBeDefined();
    });
    fireEvent.click(nightRadio);
    fireEvent.click(roseRadio);
    fireEvent.click(screen.getByRole('button', { name: /保\s?存/ }));

    await waitFor(() => {
      expect(mocks.saveSystemUiConfig).toHaveBeenCalledWith(
        expect.objectContaining({
          loginBackground: 'night',
          primaryColor: '#e5484d'
        })
      );
    });
  });
});
