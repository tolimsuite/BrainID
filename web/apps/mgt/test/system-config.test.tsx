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
  refreshSystemConfigCache: vi.fn()
}));

vi.mock('../src/modules/setting/system/service', () => ({
  getSystemConfig: mocks.getSystemConfig,
  saveSystemConfig: mocks.saveSystemConfig,
  restoreSystemDefaults: mocks.restoreSystemDefaults,
  refreshSystemConfigCache: mocks.refreshSystemConfigCache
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
});

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
  vi.clearAllMocks();
});

describe('System configuration page', () => {
  it('loads the current configuration in a card and saves the system name', async () => {
    const { container } = renderPage();

    expect(await screen.findByText('配置全局生效的系统名称与系统图标。')).toBeDefined();
    expect(container.querySelector('.ant-pro-card')).not.toBeNull();
    const nameInput = (await screen.findByPlaceholderText('请输入系统名称')) as HTMLInputElement;
    expect(nameInput.value).toBe('BrainID');
    expect(screen.getByText('上传图标')).toBeDefined();

    fireEvent.change(nameInput, { target: { value: 'Acme ID' } });
    fireEvent.click(screen.getByRole('button', { name: /保\s?存/ }));

    await waitFor(() => {
      expect(mocks.saveSystemConfig).toHaveBeenCalledWith(
        expect.objectContaining({ name: 'Acme ID' })
      );
    });
  });

  it('rejects HTML tags in the system name', async () => {
    renderPage();

    const nameInput = (await screen.findByPlaceholderText('请输入系统名称')) as HTMLInputElement;
    fireEvent.change(nameInput, { target: { value: '<script>x</script>' } });
    fireEvent.click(screen.getByRole('button', { name: /保\s?存/ }));

    expect(await screen.findByText('系统名称不能包含 HTML 标签或控制字符')).toBeDefined();
    expect(mocks.saveSystemConfig).not.toHaveBeenCalled();
  });

  it('restores defaults after confirmation and refreshes cache', async () => {
    renderPage();

    fireEvent.click(await screen.findByRole('button', { name: /刷新缓存/ }));
    await waitFor(() => {
      expect(mocks.refreshSystemConfigCache).toHaveBeenCalled();
    });

    fireEvent.click(screen.getByRole('button', { name: /恢复默认/ }));
    const confirm = await screen.findByRole('button', { name: /确\s?认/ });
    fireEvent.click(confirm);
    await waitFor(() => {
      expect(mocks.restoreSystemDefaults).toHaveBeenCalled();
    });
  });
});
