import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { SessionUnavailable } from '../src/components/session-unavailable';

afterEach(cleanup);

describe('SessionUnavailable', () => {
  it('shows the unavailable copy and retries on demand', () => {
    const onRetry = vi.fn();
    render(
      <SessionUnavailable
        title="Service unavailable"
        description="The service cannot be reached right now."
        retryLabel="Retry"
        onRetry={onRetry}
      />
    );

    expect(screen.getByText('Service unavailable')).toBeDefined();
    expect(screen.getByText('The service cannot be reached right now.')).toBeDefined();
    fireEvent.click(screen.getByRole('button', { name: 'Retry' }));
    expect(onRetry).toHaveBeenCalledTimes(1);
  });
});
