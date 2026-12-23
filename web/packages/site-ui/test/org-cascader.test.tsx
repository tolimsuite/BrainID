import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { OrgCascader } from '../src/components/org-cascader';

afterEach(cleanup);

const ROOT = { id: 'root', name: '总公司' };
const CHILDREN = [
  { id: 'rnd', name: '研发部' },
  { id: 'ops', name: '运维部' }
];

function renderCascader() {
  const fetchRoot = vi.fn(async () => ROOT);
  const fetchChildren = vi.fn(async () => CHILDREN);

  render(<OrgCascader open fetchRoot={fetchRoot} fetchChildren={fetchChildren} />);

  return { fetchRoot, fetchChildren };
}

describe('OrgCascader', () => {
  it('loads the root organization on mount', async () => {
    const { fetchRoot } = renderCascader();

    expect(await screen.findByText('总公司')).toBeDefined();
    expect(fetchRoot).toHaveBeenCalledTimes(1);
  });

  it('lazily loads child organizations', async () => {
    const { fetchChildren } = renderCascader();

    fireEvent.click(await screen.findByText('总公司'));

    await waitFor(() => {
      expect(fetchChildren).toHaveBeenCalledWith('root');
    });
    expect(await screen.findByText('研发部')).toBeDefined();
    expect(screen.getByText('运维部')).toBeDefined();
  });

  it('renders no options when the root cannot be loaded', async () => {
    render(
      <OrgCascader open fetchRoot={async () => undefined} fetchChildren={async () => []} />
    );

    await waitFor(() => {
      expect(screen.queryByText('总公司')).toBeNull();
    });
  });
});
