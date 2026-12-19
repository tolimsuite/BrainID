import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { act, cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { App } from 'antd';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { SyncHistory } from '../src/modules/account/identity-source-detail/components/sync-history/sync-history';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

const mocks = vi.hoisted(() => ({
  getIdentitySourceSyncHistoryList: vi.fn(),
  executeIdentitySourceSync: vi.fn(),
  getIdentitySourceSyncRecordList: vi.fn()
}));

vi.mock('../src/modules/account/identity-source-detail/service', () => ({
  getIdentitySourceSyncHistoryList: mocks.getIdentitySourceSyncHistoryList,
  executeIdentitySourceSync: mocks.executeIdentitySourceSync,
  getIdentitySourceSyncRecordList: mocks.getIdentitySourceSyncRecordList
}));

const pendingRow = { id: 'sync-1', status: 'pending' };
const successRow = { id: 'sync-1', status: 'success' };

function renderHistory() {
  const i18n = createI18n({
    defaultLocale: 'zh-CN',
    fallbackLocale: 'en-US',
    messages: { 'zh-CN': zhCN, 'en-US': enUS }
  });
  return render(
    <I18nProvider i18n={i18n}>
      <App>
        <SyncHistory identitySourceId="source-1" />
      </App>
    </I18nProvider>
  );
}

beforeEach(() => {
  mocks.getIdentitySourceSyncHistoryList.mockResolvedValue({ list: [successRow], total: 1 });
  mocks.executeIdentitySourceSync.mockResolvedValue({ success: true });
});

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
  vi.clearAllMocks();
  vi.restoreAllMocks();
});

describe('SyncHistory', () => {
  it('stops the reload interval after the sync rows are no longer pending', async () => {
    const intervalSpy = vi
      .spyOn(window, 'setInterval')
      .mockReturnValue(42 as unknown as ReturnType<typeof setInterval>);
    const clearSpy = vi.spyOn(window, 'clearInterval').mockImplementation(() => undefined);

    renderHistory();
    expect(await screen.findByText('一键拉取')).toBeDefined();

    fireEvent.click(screen.getByRole('button', { name: /一键拉取/ }));
    fireEvent.click(await screen.findByRole('button', { name: /确\s?认/ }));

    await waitFor(() => {
      expect(intervalSpy).toHaveBeenCalled();
    });

    mocks.getIdentitySourceSyncHistoryList.mockResolvedValue({
      list: [successRow],
      total: 1
    });
    const reload = intervalSpy.mock.calls[0]![0] as () => void;
    await act(async () => {
      reload();
    });

    await waitFor(() => {
      expect(clearSpy).toHaveBeenCalledWith(42);
    });
  });
});
