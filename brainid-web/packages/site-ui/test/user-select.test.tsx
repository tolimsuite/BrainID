import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { UserSelect } from '../src/components/user-select';

afterEach(() => {
  cleanup();
  vi.useRealTimers();
});

const USERS = [
  { id: 'u1', username: 'admin', fullName: '系统管理员' },
  { id: 'u2', username: 'zhangsan', fullName: '张三' }
];

function renderSelect(overrides: Partial<Parameters<typeof UserSelect>[0]> = {}) {
  const searchUsers = vi.fn(async () => USERS);
  const fetchUsersByIds = vi.fn(async () => USERS);

  const result = render(
    <UserSelect open searchUsers={searchUsers} fetchUsersByIds={fetchUsersByIds} {...overrides} />
  );

  return { searchUsers, fetchUsersByIds, ...result };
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
});
