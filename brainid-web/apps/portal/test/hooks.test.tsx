import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { useAsyncData } from '../src/hooks/use-async-data';

afterEach(cleanup);

function AsyncProbe({ loader }: Readonly<{ loader: () => Promise<string> }>) {
  const { data, loading, error, refresh } = useAsyncData(loader);
  return (
    <div>
      <span data-testid="loading">{String(loading)}</span>
      <span data-testid="data">{data ?? ''}</span>
      <span data-testid="error">{error?.message ?? ''}</span>
      <button data-testid="refresh" type="button" onClick={refresh} />
    </div>
  );
}

describe('useAsyncData', () => {
  it('loads data and clears the loading flag', async () => {
    const loader = vi.fn(async () => 'result');
    render(<AsyncProbe loader={loader} />);

    expect(screen.getByTestId('loading').textContent).toBe('true');
    await waitFor(() => {
      expect(screen.getByTestId('data').textContent).toBe('result');
    });
    expect(screen.getByTestId('loading').textContent).toBe('false');
    expect(screen.getByTestId('error').textContent).toBe('');
  });

  it('surfaces loader errors', async () => {
    const loader = vi.fn(async () => {
      throw new Error('boom');
    });
    render(<AsyncProbe loader={loader} />);

    await waitFor(() => {
      expect(screen.getByTestId('error').textContent).toBe('boom');
    });
  });

  it('reloads on refresh', async () => {
    let value = 'first';
    const loader = vi.fn(async () => value);
    render(<AsyncProbe loader={loader} />);

    await waitFor(() => {
      expect(screen.getByTestId('data').textContent).toBe('first');
    });

    value = 'second';
    fireEvent.click(screen.getByTestId('refresh'));

    await waitFor(() => {
      expect(screen.getByTestId('data').textContent).toBe('second');
    });
    expect(loader).toHaveBeenCalledTimes(2);
  });
});
