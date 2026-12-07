import { cleanup, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { RouteError } from './route-error';
import { RoutePending } from './route-pending';

afterEach(cleanup);

describe('RouteError', () => {
  it('renders the supplied message inside an alert with the title', () => {
    render(
      <RouteError
        error={new Error('Loader request failed')}
        title="Page unavailable"
        message="Try again later"
        retryLabel="Retry"
        onRetry={() => {}}
      />
    );

    expect(screen.getByRole('alert')).toBeDefined();
    expect(screen.getByText('Page unavailable')).toBeDefined();
    expect(screen.getByText('Try again later')).toBeDefined();
    expect(screen.queryByText('Loader request failed')).toBeNull();
  });

  it('falls back to the error message when no message is supplied', () => {
    render(
      <RouteError
        error={new Error('Loader request failed')}
        title="Page unavailable"
        retryLabel="Retry"
        onRetry={() => {}}
      />
    );

    expect(screen.getByText('Loader request failed')).toBeDefined();
  });

  it('invokes the retry action when the retry button is pressed', async () => {
    const onRetry = vi.fn();
    const user = userEvent.setup();
    render(<RouteError title="Page unavailable" retryLabel="Retry" onRetry={onRetry} />);

    await user.click(screen.getByRole('button', { name: 'Retry' }));

    expect(onRetry).toHaveBeenCalledTimes(1);
  });
});

describe('RoutePending', () => {
  it('exposes the loading label through a status role', () => {
    render(<RoutePending label="Loading…" />);

    const status = screen.getByRole('status');

    expect(status).toBeDefined();
    expect(status.textContent).toContain('Loading…');
    expect(status.getAttribute('aria-busy')).toBe('true');
  });
});
