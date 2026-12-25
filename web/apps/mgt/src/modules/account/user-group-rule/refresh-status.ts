export const REFRESH_POLL_INTERVAL_MS = 1200;

export function isRefreshPending(status?: string): boolean {
  return status === 'pending' || status === 'running';
}
