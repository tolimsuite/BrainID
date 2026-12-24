import { createI18n } from '@brainid/site-i18n';
import type { I18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { act, cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { useState } from 'react';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { UserSelect } from '../src/components/user-select';
import { siteUiLocales } from '../src/locales';

afterEach(() => {
  cleanup();
  vi.useRealTimers();
});

const USERS = [
  { id: 'u1', username: 'admin', fullName: '系统管理员' },
  { id: 'u2', username: 'zhangsan', fullName: '张三' }
];

function createTestI18n(locale = 'zh-CN'): I18n {
  return createI18n({ defaultLocale: locale, fallbackLocale: 'zh-CN', messages: siteUiLocales });
}

function renderSelect(
  overrides: Partial<Parameters<typeof UserSelect>[0]> = {},
  locale = 'zh-CN'
) {
  const searchUsers = overrides.searchUsers ?? vi.fn(async () => USERS);
  const fetchUsersByIds = overrides.fetchUsersByIds ?? vi.fn(async () => USERS);

  const result = render(
    <I18nProvider i18n={createTestI18n(locale)}>
      <UserSelect open searchUsers={searchUsers} fetchUsersByIds={fetchUsersByIds} {...overrides} />
    </I18nProvider>
  );

  return { searchUsers, fetchUsersByIds, ...result };
}

function ControlledMultiUserSelect({
  searchUsers,
  fetchUsersByIds
}: {
  searchUsers: (keyword?: string) => Promise<typeof USERS>;
  fetchUsersByIds: (ids: string[]) => Promise<typeof USERS>;
}) {
  const [value, setValue] = useState<string[]>([]);
  return (
    <I18nProvider i18n={createTestI18n()}>
      <UserSelect
        open
        mode="multiple"
        value={value}
        onChange={(next) => setValue(next as string[])}
        searchUsers={searchUsers}
        fetchUsersByIds={fetchUsersByIds}
      />
    </I18nProvider>
  );
}

describe('UserSelect', () => {
  it('searches users on focus and renders avatar names', async () => {
    const { searchUsers } = renderSelect();

    fireEvent.focus(screen.getByRole('combobox'));

    expect(await screen.findByText('系统管理员')).toBeDefined();
    expect(screen.getByText('admin')).toBeDefined();
    expect(searchUsers).toHaveBeenCalledWith(undefined);
  });

  it('debounces keyword searches', async () => {
    const { searchUsers } = renderSelect();

    fireEvent.change(screen.getByRole('combobox'), { target: { value: 'zhang' } });
    expect(searchUsers).not.toHaveBeenCalledWith('zhang');

    await waitFor(
      () => {
        expect(searchUsers).toHaveBeenCalledWith('zhang');
      },
      { timeout: 2000 }
    );
  });

  it('preloads the labels for an initial value', async () => {
    const { fetchUsersByIds } = renderSelect({ value: ['u1'] });

    await waitFor(() => {
      expect(fetchUsersByIds).toHaveBeenCalledWith(['u1']);
    });
    expect(await screen.findByTitle('系统管理员')).toBeDefined();
  });

  it('shows a localized failure state and retries a failed search', async () => {
    const searchUsers = vi
      .fn()
      .mockRejectedValueOnce(new Error('network'))
      .mockResolvedValueOnce(USERS);
    renderSelect({ searchUsers });

    fireEvent.focus(screen.getByRole('combobox'));

    expect(await screen.findByText('用户加载失败')).toBeDefined();
    expect(document.querySelector('.ant-spin')).toBeNull();
    fireEvent.click(screen.getByRole('button', { name: '重试' }));
    expect(await screen.findByText('系统管理员')).toBeDefined();
    expect(searchUsers).toHaveBeenCalledTimes(2);
  });

  it('shows a retry state when loading initial values fails', async () => {
    const fetchUsersByIds = vi
      .fn()
      .mockRejectedValueOnce(new Error('network'))
      .mockResolvedValueOnce(USERS);
    renderSelect({ fetchUsersByIds, value: ['u1'] });

    expect(await screen.findByText('用户加载失败')).toBeDefined();
    expect(screen.queryByTitle('系统管理员')).toBeNull();
    fireEvent.click(screen.getByRole('button', { name: '重试' }));
    expect(await screen.findByTitle('系统管理员')).toBeDefined();
    expect(fetchUsersByIds).toHaveBeenCalledTimes(2);
  });

  it('localizes the failure state in English', async () => {
    const searchUsers = vi.fn(async () => {
      throw new Error('network');
    });
    renderSelect({ searchUsers }, 'en-US');

    fireEvent.focus(screen.getByRole('combobox'));

    expect(await screen.findByText('Failed to load users')).toBeDefined();
    expect(screen.getByRole('button', { name: 'Retry' })).toBeDefined();
  });

  it('ignores a stale search response after a newer search completes', async () => {
    let resolveFirst: (users: typeof USERS) => void = () => undefined;
    const first = new Promise<typeof USERS>((resolve) => {
      resolveFirst = resolve;
    });
    const searchUsers = vi.fn().mockReturnValueOnce(first).mockResolvedValueOnce(USERS);
    renderSelect({ searchUsers });
    const combobox = screen.getByRole('combobox');

    fireEvent.focus(combobox);
    fireEvent.change(combobox, { target: { value: 'zhang' } });
    await waitFor(
      () => {
        expect(searchUsers).toHaveBeenCalledWith('zhang');
      },
      { timeout: 2000 }
    );
    expect(await screen.findByText('系统管理员')).toBeDefined();

    await act(async () => {
      resolveFirst([{ id: 'u3', username: 'stale', fullName: '过期用户' }]);
      await first;
    });

    expect(screen.queryByText('过期用户')).toBeNull();
    expect(screen.getByText('系统管理员')).toBeDefined();
  });

  it('keeps the search candidates when selecting a user in multi-select', async () => {
    const searchUsers = vi.fn(async () => USERS);
    const fetchUsersByIds = vi.fn(async () => [USERS[0]]);
    render(<ControlledMultiUserSelect searchUsers={searchUsers} fetchUsersByIds={fetchUsersByIds} />);
    const combobox = screen.getByRole('combobox');

    fireEvent.focus(combobox);
    expect(await screen.findByText('张三')).toBeDefined();

    const option = screen.getByText('系统管理员').closest('.ant-select-item-option');
    expect(option).not.toBeNull();
    fireEvent.click(option as Element);

    await waitFor(() => {
      expect(fetchUsersByIds).toHaveBeenCalledWith(['u1']);
    });
    expect(screen.getByText('张三')).toBeDefined();
  });
});
