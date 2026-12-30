import { act, cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { PositionSelect } from '../src/components/position-select';

afterEach(cleanup);

const POSITIONS = [
  { id: 'p1', name: '研发工程师', code: 'dev_engineer' },
  { id: 'p2', name: '产品经理', code: 'product_manager' }
];

describe('PositionSelect', () => {
  it('loads and renders positions once', async () => {
    const fetchPositions = vi.fn(async () => POSITIONS);
    render(<PositionSelect open fetchPositions={fetchPositions} />);

    expect(await screen.findByText('研发工程师')).toBeDefined();
    expect(screen.getByText('产品经理')).toBeDefined();
    expect(fetchPositions).toHaveBeenCalledTimes(1);
  });

  it('displays the selected position name for an id value', async () => {
    const fetchPositions = vi.fn(async () => POSITIONS);
    render(<PositionSelect open value="p2" fetchPositions={fetchPositions} />);

    expect((await screen.findAllByTitle('产品经理')).length).toBeGreaterThan(0);
  });

  it('filters options by name and code', async () => {
    const fetchPositions = vi.fn(async () => POSITIONS);
    render(<PositionSelect open fetchPositions={fetchPositions} />);
    await screen.findByText('研发工程师');

    fireEvent.change(screen.getByRole('combobox'), { target: { value: 'product' } });
    expect(screen.getByText('产品经理')).toBeDefined();
    expect(screen.queryByText('研发工程师')).toBeNull();

    fireEvent.change(screen.getByRole('combobox'), { target: { value: 'dev_' } });
    expect(screen.getByText('研发工程师')).toBeDefined();
    expect(screen.queryByText('产品经理')).toBeNull();
  });

  it('retries loading when the dropdown opens after a failure', async () => {
    const fetchPositions = vi
      .fn()
      .mockRejectedValueOnce(new Error('network'))
      .mockResolvedValueOnce(POSITIONS);
    render(<PositionSelect fetchPositions={fetchPositions} />);
    await waitFor(() => expect(fetchPositions).toHaveBeenCalledTimes(1));
    await act(async () => {
      await Promise.resolve();
    });

    fireEvent.mouseDown(screen.getByRole('combobox'));

    expect(await screen.findByText('研发工程师')).toBeDefined();
    expect(fetchPositions).toHaveBeenCalledTimes(2);
  });
});
