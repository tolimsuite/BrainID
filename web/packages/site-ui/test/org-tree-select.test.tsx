import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { OrgTreeSelect } from '../src/components/org-tree-select';

afterEach(cleanup);

const ROOT = { id: 'root', name: '总公司' };
const CHILDREN = [
  { id: 'rnd', name: '研发部' },
  { id: 'ops', name: '运维部' }
];

function renderTreeSelect() {
  const fetchRoot = vi.fn(async () => ROOT);
  const fetchChildren = vi.fn(async () => CHILDREN);

  render(<OrgTreeSelect open fetchRoot={fetchRoot} fetchChildren={fetchChildren} />);

  return { fetchRoot, fetchChildren };
}

describe('OrgTreeSelect', () => {
  it('loads the root organization on mount', async () => {
    const { fetchRoot } = renderTreeSelect();

    expect(await screen.findByText('总公司')).toBeDefined();
    expect(fetchRoot).toHaveBeenCalledTimes(1);
  });

  it('lazily loads children when a node is expanded', async () => {
    const { fetchChildren } = renderTreeSelect();

    await screen.findByText('总公司');
    const switcher = document.querySelector('.ant-select-tree-switcher');
    expect(switcher).not.toBeNull();
    fireEvent.click(switcher!);

    await waitFor(() => {
      expect(fetchChildren).toHaveBeenCalledWith('root');
    });
    expect(await screen.findByText('研发部')).toBeDefined();
    expect(screen.getByText('运维部')).toBeDefined();
  });
});
