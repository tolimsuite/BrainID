import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { App } from 'antd';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import Message from '../src/modules/setting/message';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

const mocks = vi.hoisted(() => ({
  getMailTemplateList: vi.fn(),
  getMailProviderConfig: vi.fn(),
  getSmsTemplateList: vi.fn(),
  getSmsProviderConfig: vi.fn()
}));

vi.mock('../src/modules/setting/message/service', () => ({
  getMailTemplateList: mocks.getMailTemplateList,
  getMailTemplate: vi.fn(),
  getSmsTemplateList: mocks.getSmsTemplateList,
  disableCustomTemplate: vi.fn(),
  saveMailTemplate: vi.fn(),
  disableMailProvider: vi.fn(),
  getMailProviderConfig: mocks.getMailProviderConfig,
  saveMailProvider: vi.fn(),
  saveSmsProviderConfig: vi.fn(),
  disableSmsProvider: vi.fn(),
  getSmsProviderConfig: mocks.getSmsProviderConfig,
  smsTest: vi.fn()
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
        <Message />
      </App>
    </I18nProvider>
  );
}

beforeEach(() => {
  window.history.replaceState(null, '', '/setting/message');
  mocks.getMailTemplateList.mockResolvedValue([
    {
      code: 'welcome_mail',
      name: '欢迎邮件',
      description: '用户注册成功后的欢迎邮件',
      custom: true,
      content: '<h3>欢迎</h3>'
    },
    {
      code: 'login',
      name: '登录验证',
      description: '登录验证码邮件',
      custom: false,
      content: '<h3>登录验证码</h3>'
    }
  ]);
  mocks.getMailProviderConfig.mockResolvedValue({
    enabled: true,
    provider: 'customize',
    smtpUrl: 'smtp.brainid.cn',
    port: 465,
    safetyType: 'ssl',
    username: 'noreply@brainid.cn',
    secret: 'mail-secret'
  });
  mocks.getSmsTemplateList.mockResolvedValue([
    {
      type: 'login',
      name: '登录验证码',
      content: '您的登录验证码为 ${code}，5分钟内有效。',
      language: 'zh',
      category: 'code'
    }
  ]);
  mocks.getSmsProviderConfig.mockResolvedValue({
    enabled: true,
    provider: 'aliyun',
    language: 'zh',
    config: {
      provider: 'aliyun',
      accessKeyId: 'LTAI5tMockKeyId',
      accessKeySecret: 'mock-secret',
      signName: 'BrainID'
    },
    templates: [{ type: 'login', code: 'SMS_100001' }]
  });
});

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
  vi.clearAllMocks();
});

describe('MessagePage', () => {
  it('renders the mail template list on the default tab', async () => {
    renderPage();

    expect(await screen.findByText('欢迎邮件')).toBeDefined();
    expect(screen.getByText('登录验证')).toBeDefined();
    expect(screen.getByText('自定义')).toBeDefined();
    await waitFor(() => {
      expect(mocks.getMailTemplateList).toHaveBeenCalled();
    });
    expect(window.location.search).toBe('?type=mail_template');
  });

  it('shows the mail provider configuration on the mail tab', async () => {
    renderPage();

    fireEvent.click(screen.getByRole('tab', { name: '邮件服务' }));

    expect(await screen.findByText('邮件提供商')).toBeDefined();
    expect(await screen.findByText('服务提供商')).toBeDefined();
    expect(await screen.findByText('密码')).toBeDefined();
    await waitFor(() => {
      expect(mocks.getMailProviderConfig).toHaveBeenCalled();
    });
  });

  it('shows the sms provider configuration and send scenarios on the sms tab', async () => {
    renderPage();

    fireEvent.click(screen.getByRole('tab', { name: '短信服务' }));

    expect(await screen.findByText('发送场景')).toBeDefined();
    expect(await screen.findByText('登录验证码')).toBeDefined();
    expect(screen.getAllByText('模板ID/CODE').length).toBeGreaterThan(0);
    await waitFor(() => {
      expect(mocks.getSmsTemplateList).toHaveBeenCalledWith('zh');
    });
  });
});
