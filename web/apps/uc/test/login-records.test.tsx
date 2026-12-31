import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { App } from 'antd';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { LoginRecordsView } from '../src/modules/account/components/login-records';
import { formatDateTime } from '../src/modules/account/model';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

const mocks = vi.hoisted(() => ({
  fetchLoginRecords: vi.fn()
}));

vi.mock('../src/modules/account/requests', () => ({
  fetchLoginRecords: mocks.fetchLoginRecords
}));

function createTestI18n() {
  return createI18n({
    defaultLocale: 'zh-CN',
    fallbackLocale: 'en-US',
    messages: { 'zh-CN': zhCN, 'en-US': enUS }
  });
}

function renderView() {
  return render(
    <I18nProvider i18n={createTestI18n()}>
      <App>
        <LoginRecordsView />
      </App>
    </I18nProvider>
  );
}

function createRecords() {
  const recent = new Date(Date.now() - (10 * 60 + 20) * 1000).toISOString();
  const earlier = new Date(Date.now() - 2 * 24 * 60 * 60 * 1000).toISOString();
  return {
    items: [
      {
        id: 'record-1',
        eventType: 'login_uc',
        method: 'username_password',
        status: 'success',
        userAgent: {
          browser: 'Chrome',
          browserMajorVersion: '120',
          platform: 'macOS',
          platformVersion: '14.5'
        },
        geoLocation: {
          ip: '10.0.0.1',
          provinceName: '广东省',
          cityName: '深圳市',
          provider: { name: '中国移动' }
        },
        eventTime: recent
      },
      {
        id: 'record-2',
        eventType: 'login_mgt',
        method: 'mail',
        status: 'fail',
        userAgent: {
          browser: 'Edge',
          browserMajorVersion: '125',
          platform: 'Windows',
          platformVersion: '11'
        },
        geoLocation: {
          ip: '192.168.1.20',
          provinceName: '上海市',
          cityName: '上海市',
          provider: { provider: '中国电信' }
        },
        eventTime: earlier
      },
      {
        id: 'record-3',
        eventType: 'app_sso',
        appName: '审批门户',
        appIcon: 'https://app.example/icon.png',
        method: 'oidc',
        status: 'success',
        eventTime: earlier
      }
    ],
    total: 25,
    current: 1
  };
}

beforeEach(() => {
  mocks.fetchLoginRecords.mockResolvedValue(createRecords());
});

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
  vi.clearAllMocks();
});

describe('LoginRecordsView', () => {
  it('renders login records with mapped apps, methods, devices, locations and times', async () => {
    const records = createRecords();
    renderView();

    expect(await screen.findByText('用户中心登录')).toBeDefined();
    expect(mocks.fetchLoginRecords).toHaveBeenCalledWith({ current: 1, pageSize: 10 });

    expect(screen.getByText('管理后台登录')).toBeDefined();
    expect(screen.getByText('审批门户')).toBeDefined();
    expect(screen.getByText('账号名称+密码')).toBeDefined();
    expect(screen.getByText('邮箱验证码')).toBeDefined();
    expect(screen.getByText('进入子应用')).toBeDefined();
    expect(screen.getAllByText('成功').length).toBeGreaterThan(0);
    expect(screen.getByText('失败')).toBeDefined();

    expect(screen.getByText('设备：Chrome 120')).toBeDefined();
    expect(screen.getByText('系统：macOS 14.5')).toBeDefined();
    expect(screen.getByText('登录IP：10.0.0.1')).toBeDefined();
    expect(screen.getByText('登录地：广东省深圳市 中国移动')).toBeDefined();
    expect(screen.getByText('设备：Edge 125')).toBeDefined();
    expect(screen.getByText('系统：Windows 11')).toBeDefined();
    expect(screen.getByText('登录地：上海市 中国电信')).toBeDefined();
    expect(screen.getByText('设备：无')).toBeDefined();
    expect(screen.getByText('系统：无')).toBeDefined();
    expect(screen.getByText('登录IP：无')).toBeDefined();
    expect(screen.getByText('登录地：未获取')).toBeDefined();

    expect(screen.getByText(formatDateTime(records.items[0].eventTime) as string)).toBeDefined();
    expect(screen.getAllByText('10分钟前').length).toBeGreaterThan(0);
    expect(screen.getAllByText('2天前').length).toBeGreaterThan(0);

    expect(document.querySelector('img[src="/ui-assets/BrainID.svg"]')).not.toBeNull();
    expect(document.querySelector('img[src="https://app.example/icon.png"]')).not.toBeNull();
  });

  it('renders localized pagination and loads the next page', async () => {
    renderView();
    await screen.findByText('用户中心登录');

    expect(screen.getByText('共 25 条')).toBeDefined();
    expect(screen.getByText(/10\s*条\/页/)).toBeDefined();
    expect(document.querySelector('.ant-pagination-options-quick-jumper input')).not.toBeNull();

    const page2 = document.querySelector('.ant-pagination-item-2 a');
    expect(page2).not.toBeNull();
    fireEvent.click(page2 as Element);
    await waitFor(() => {
      expect(mocks.fetchLoginRecords).toHaveBeenLastCalledWith({ current: 2, pageSize: 10 });
    });
  });

  it('renders an error state and retries', async () => {
    mocks.fetchLoginRecords.mockRejectedValueOnce(new Error('network'));
    renderView();

    expect(await screen.findByText('加载登录记录失败')).toBeDefined();
    fireEvent.click(screen.getByRole('button', { name: /重\s?试/ }));

    expect(await screen.findByText('用户中心登录')).toBeDefined();
    expect(mocks.fetchLoginRecords).toHaveBeenCalledTimes(2);
  });

  it('renders an empty state', async () => {
    mocks.fetchLoginRecords.mockResolvedValue({ items: [], total: 0, current: 1 });
    renderView();

    expect(await screen.findByText('暂无登录记录')).toBeDefined();
  });
});
