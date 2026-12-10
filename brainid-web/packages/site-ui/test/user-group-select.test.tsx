import { cleanup, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { UserGroupSelect } from '../src/components/user-group-select';

afterEach(cleanup);

function renderSelect(fetchPage: (page: { current: number; pageSize: number }) => Promise<any>) {
  return render(<UserGroupSelect open fetchPage={fetchPage} />);
}

describe('UserGroupSelect', () => {
  it('loads and renders the user groups', async () => {
    const fetchPage = vi.fn(async () => ({
      data: [
        { id: 'g1', name: '研发组' },
        { id: 'g2', name: '运维组' }
      ],
      total: 2
    }));

    renderSelect(fetchPage);

    expect(await screen.findByText('研发组')).toBeDefined();
    expect(screen.getByText('运维组')).toBeDefined();
    expect(fetchPage).toHaveBeenCalledTimes(1);
    expect(fetchPage).toHaveBeenCalledWith({ current: 1, pageSize: 100 });
  });

  it('loads every page until the total is reached', async () => {
    const fetchPage = vi.fn(async ({ current }: { current: number; pageSize: number }) =>
      current === 1
        ? { data: [{ id: 'g1', name: '研发组' }], total: 101 }
        : { data: [{ id: 'g2', name: '运维组' }], total: 101 }
    );

    renderSelect(fetchPage);

    expect(await screen.findByText('运维组')).toBeDefined();
    expect(fetchPage).toHaveBeenCalledTimes(2);
    expect(fetchPage).toHaveBeenLastCalledWith({ current: 2, pageSize: 100 });
  });

  it('stops after an empty page', async () => {
    const fetchPage = vi.fn(async ({ current }: { current: number; pageSize: number }) =>
      current === 1 ? { data: [{ id: 'g1', name: '研发组' }] } : { data: [] }
    );

    renderSelect(fetchPage);

    expect(await screen.findByText('研发组')).toBeDefined();
    expect(fetchPage).toHaveBeenCalledTimes(2);
  });
});
