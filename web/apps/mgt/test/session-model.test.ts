import { describe, expect, it } from 'vitest';

import type { SessionList } from '../src/modules/monitor/session/data';
import { collectSessionIds } from '../src/modules/monitor/session/model';

function row(overrides: Partial<SessionList>): SessionList {
  return {
    id: 'row-1',
    username: 'user',
    loginTime: '2026-12-09 09:00:00',
    lastRequest: '2026-12-09 18:22:00',
    sessionId: 's1',
    ...overrides
  };
}

describe('collectSessionIds', () => {
  it('collects every session id from grouped rows rather than only primary row keys', () => {
    const rows = [
      row({ id: 'user-1', sessionId: 's1', sessionIds: ['s1', 's2'] }),
      row({ id: 'user-2', sessionId: 's3', sessionIds: ['s3', 's4'] })
    ];

    const ids = collectSessionIds(rows);

    expect(ids).toEqual(['s1', 's2', 's3', 's4']);
    expect(ids).not.toEqual(['s1', 's3']);
    expect(ids.join(',')).toBe('s1,s2,s3,s4');
  });

  it('deduplicates overlapping ids and falls back to primary sessionId', () => {
    const rows = [
      row({ sessionId: 's1', sessionIds: ['s1', 's2', 's2'] }),
      row({ sessionId: 's2', sessionIds: [] }),
      row({ sessionId: 's5' }),
      row({ sessionId: '', sessionIds: [] })
    ];

    expect(collectSessionIds(rows)).toEqual(['s1', 's2', 's5']);
  });

  it('skips missing rows and rows without any session id', () => {
    expect(collectSessionIds([undefined, row({ sessionId: '', sessionIds: undefined })])).toEqual(
      []
    );
  });
});
