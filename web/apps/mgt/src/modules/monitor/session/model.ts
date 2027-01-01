import type { SessionList } from './data';

export function collectSessionIds(rows: readonly (SessionList | undefined)[]): string[] {
  const sessionIds = new Set<string>();
  for (const row of rows) {
    if (!row) {
      continue;
    }
    const candidates = row.sessionIds?.length
      ? row.sessionIds
      : row.sessionId
        ? [row.sessionId]
        : [];
    for (const id of candidates) {
      if (id) {
        sessionIds.add(id);
      }
    }
  }
  return [...sessionIds];
}
