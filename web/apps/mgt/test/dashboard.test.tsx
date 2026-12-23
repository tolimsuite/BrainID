import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { DashboardPage } from '../src/modules/dashboard';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

const mocks = vi.hoisted(() => ({
  fetchOverview: vi.fn(),
  fetchAuthnQuantity: vi.fn(),
  fetchAuthnHotProvider: vi.fn(),
  fetchAuthnZone: vi.fn(),
  fetchAppVisitRank: vi.fn()
}));

vi.mock('../src/modules/dashboard/requests', () => ({
  fetchOverview: mocks.fetchOverview,
  fetchAuthnQuantity: mocks.fetchAuthnQuantity,
  fetchAuthnHotProvider: mocks.fetchAuthnHotProvider,
  fetchAuthnZone: mocks.fetchAuthnZone,
  fetchAppVisitRank: mocks.fetchAppVisitRank
}));

vi.mock('@ant-design/charts', () => ({
  Column: () => <div data-testid="authn-quantity-chart" />,
  Bar: () => <div data-testid="app-visit-rank-chart" />,
  Pie: () => <div data-testid="hot-provider-chart" />
}));

vi.mock('echarts', () => ({
  registerMap: vi.fn(),
  getInstanceByDom: vi.fn(() => undefined),
  init: vi.fn(() => ({ setOption: vi.fn(), resize: vi.fn(), dispose: vi.fn() }))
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
      <DashboardPage />
    </I18nProvider>
  );
}

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
  vi.clearAllMocks();
});

describe('DashboardPage', () => {
  it('renders the overview statistics and the chart titles', async () => {
    mocks.fetchOverview.mockResolvedValue({
      todayAuthnCount: '42',
      idpCount: '3',
      userCount: '120',
      appCount: '8'
    });
    mocks.fetchAuthnQuantity.mockResolvedValue([{ name: '10:00', count: 5, status: 'success' }]);
    mocks.fetchAppVisitRank.mockResolvedValue([{ name: '人事系统', count: 30 }]);
    mocks.fetchAuthnHotProvider.mockResolvedValue([{ name: '用户名密码', count: 12 }]);
    mocks.fetchAuthnZone.mockResolvedValue([{ name: '110000', count: 6 }]);
    renderPage();

    expect(await screen.findByText('今日认证次数')).toBeDefined();
    expect(await screen.findByText('42')).toBeDefined();
    expect(screen.getByText('认证数量')).toBeDefined();
    expect(screen.getByText('应用访问排行')).toBeDefined();
    expect(screen.getByText('热门认证方式')).toBeDefined();
    expect(screen.getByText('认证区域')).toBeDefined();
    expect(await screen.findByTestId('authn-quantity-chart')).toBeDefined();
  });

  it('requests the default today range in the api format', async () => {
    mocks.fetchOverview.mockResolvedValue(undefined);
    mocks.fetchAuthnQuantity.mockResolvedValue([]);
    mocks.fetchAppVisitRank.mockResolvedValue([]);
    mocks.fetchAuthnHotProvider.mockResolvedValue([]);
    mocks.fetchAuthnZone.mockResolvedValue([]);
    renderPage();

    expect(mocks.fetchAuthnQuantity).toHaveBeenCalledWith(
      expect.objectContaining({
        startTime: expect.stringMatching(/^\d{4}-\d{2}-\d{2} 00:00:00$/),
        endTime: expect.stringMatching(/^\d{4}-\d{2}-\d{2} 23:59:59$/)
      })
    );
  });

  it('shows the empty state when there is no data', async () => {
    mocks.fetchOverview.mockResolvedValue(undefined);
    mocks.fetchAuthnQuantity.mockResolvedValue([]);
    mocks.fetchAppVisitRank.mockResolvedValue([]);
    mocks.fetchAuthnHotProvider.mockResolvedValue([]);
    mocks.fetchAuthnZone.mockResolvedValue([]);
    renderPage();

    expect((await screen.findAllByText('暂无数据')).length).toBeGreaterThan(0);
  });
});
