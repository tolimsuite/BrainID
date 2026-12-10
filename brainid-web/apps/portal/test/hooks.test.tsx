import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { useAsyncData } from '../src/hooks/use-async-data';
import { usePageQuery, useRedirectUri } from '../src/hooks/use-page-query';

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

function QueryProbe() {
  const query = usePageQuery();
  const redirectUri = useRedirectUri();
  return (
    <div>
      <span data-testid="state">{String(query.state ?? '')}</span>
      <span data-testid="redirect">{redirectUri ?? ''}</span>
    </div>
  );
}

describe('usePageQuery / useRedirectUri', () => {
  it('reads the search params from the current url', () => {
    window.history.replaceState(
      {},
      '',
      '/login?state=abc&redirect_uri=https%3A%2F%2Fexample.com'
    );
    render(<QueryProbe />);

    expect(screen.getByTestId('state').textContent).toBe('abc');
    expect(screen.getByTestId('redirect').textContent).toBe('https://example.com');
  });
});
