import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { App } from 'antd';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import Storage from '../src/modules/setting/storage';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

const mocks = vi.hoisted(() => ({
  getStorageConfig: vi.fn(),
  saveStorageConfig: vi.fn(),
  disableStorage: vi.fn()
}));

vi.mock('../src/modules/setting/storage/service', () => ({
  getStorageConfig: mocks.getStorageConfig,
  saveStorageConfig: mocks.saveStorageConfig,
  disableStorage: mocks.disableStorage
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
        <Storage />
      </App>
    </I18nProvider>
  );
}

function setInput(placeholder: string, value: string): void {
  fireEvent.change(screen.getByPlaceholderText(placeholder), { target: { value } });
}

beforeEach(() => {
  mocks.getStorageConfig.mockResolvedValue({
    enabled: true,
    provider: 'aliyun_oss',
    config: {
      domain: 'oss.brainid.cn',
      accessKeyId: 'LTAI5tMockOss',
      accessKeySecret: 'mock-oss-secret',
      endpoint: 'oss-cn-qingdao.aliyuncs.com',
      bucket: 'brainid-files'
    }
  });
  mocks.saveStorageConfig.mockResolvedValue({ success: true, result: true });
  mocks.disableStorage.mockResolvedValue({ success: true, result: true });
});

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
  vi.clearAllMocks();
});

describe('StoragePage', () => {
  it('renders the storage provider configuration of Alibaba Cloud OSS', async () => {
    renderPage();

    expect(await screen.findByText('存储提供商')).toBeDefined();
    expect(await screen.findByText('阿里云OSS')).toBeDefined();
    expect(await screen.findByText('外链域名')).toBeDefined();
    expect(screen.getByText('阿里云域名')).toBeDefined();
    expect(
      (screen.getByPlaceholderText('请输入阿里云 Bucket') as HTMLInputElement).value
    ).toBe('brainid-files');
    await waitFor(() => {
      expect(mocks.getStorageConfig).toHaveBeenCalled();
    });
  });

  it('switches to S3 and saves the configuration', async () => {
    renderPage();

    fireEvent.click(await screen.findByText('S3'));

    expect(await screen.findByText('S3域名')).toBeDefined();
    expect(screen.getByText('SecretAccessKey')).toBeDefined();

    setInput('请输入 S3域名', 's3.brainid.cn');
    setInput('请输入S3 外链域名', 'files.brainid.cn');
    setInput('请输入S3 AccessKeyId', 's3-access-key');
    setInput('请输入S3 SecretAccessKey', 's3-secret-key');
    setInput('请输入S3 Bucket', 'brainid-s3');
    fireEvent.click(screen.getByRole('button', { name: /提\s?交/ }));

    await waitFor(() => {
      expect(mocks.saveStorageConfig).toHaveBeenCalledWith({
        provider: 's3',
        config: expect.objectContaining({
          endpoint: 's3.brainid.cn',
          domain: 'files.brainid.cn',
          accessKeyId: 's3-access-key',
          secretAccessKey: 's3-secret-key',
          bucket: 'brainid-s3'
        })
      });
    });
  });

  it('disables the storage service after confirmation', async () => {
    renderPage();

    const switchEl = (await screen.findAllByRole('switch'))[0];
    fireEvent.click(switchEl);

    expect((await screen.findAllByText('警告')).length).toBeGreaterThan(0);
    const confirmButtons = await screen.findAllByRole('button', { name: /确\s?认/ });
    fireEvent.click(confirmButtons[confirmButtons.length - 1]);

    await waitFor(() => {
      expect(mocks.disableStorage).toHaveBeenCalled();
    });
  });
});
