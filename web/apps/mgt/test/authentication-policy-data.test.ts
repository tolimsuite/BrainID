import dayjs from 'dayjs';
import { describe, expect, it } from 'vitest';

import {
  toPolicyFormValues,
  toPolicySaveParam
} from '../src/modules/authn/authentication-policy/data';

describe('authentication policy form mapping', () => {
  it('flattens subject rows and sends custom time/region and MFA settings', () => {
    const param = toPolicySaveParam({
      name: ' 策略 A ',
      description: ' 说明 ',
      priority: 5,
      effect: 'ALLOW',
      userScope: 'CUSTOM',
      subjects: [
        { subjectType: 'USER', subjectIds: ['u1', 'u2'] },
        { subjectType: 'USER_GROUP', subjectIds: ['g1'] },
        { subjectType: 'ORGANIZATION', subjectIds: [] }
      ],
      excludedUserIds: ['u3'],
      timeScope: 'CUSTOM',
      timeRange: [dayjs('2026-01-01T00:00:00Z'), dayjs('2026-01-02T00:00:00Z')],
      regionScope: 'INSIDE',
      regionCodes: ['220000'],
      requireMfa: true,
      mfaMethods: ['SMS', 'OTP']
    });

    expect(param.name).toBe('策略 A');
    expect(param.description).toBe('说明');
    expect(param.subjects).toEqual([
      { subjectType: 'USER', subjectId: 'u1' },
      { subjectType: 'USER', subjectId: 'u2' },
      { subjectType: 'USER_GROUP', subjectId: 'g1' }
    ]);
    expect(param.startTime).toBe('2026-01-01T00:00:00.000Z');
    expect(param.endTime).toBe('2026-01-02T00:00:00.000Z');
    expect(param.regionCodes).toEqual(['220000']);
    expect(param.requireMfa).toBe(true);
    expect(param.mfaMethods).toEqual(['SMS', 'OTP']);
  });

  it('clears MFA methods when MFA is not required', () => {
    const param = toPolicySaveParam({
      name: '不需要二次认证',
      priority: 100,
      effect: 'ALLOW',
      userScope: 'ALL_USERS',
      timeScope: 'UNLIMITED',
      regionScope: 'UNLIMITED',
      requireMfa: false,
      mfaMethods: ['SMS', 'EMAIL']
    });

    expect(param.requireMfa).toBe(false);
    expect(param.mfaMethods).toEqual([]);
  });

  it('clears hidden conditions and disables MFA for a deny policy', () => {
    const param = toPolicySaveParam({
      name: '拒绝策略',
      priority: 100,
      effect: 'DENY',
      userScope: 'ALL_USERS',
      subjects: [{ subjectType: 'USER', subjectIds: ['u1'] }],
      timeScope: 'UNLIMITED',
      timeRange: [dayjs('2026-01-01T00:00:00Z'), dayjs('2026-01-02T00:00:00Z')],
      regionScope: 'UNLIMITED',
      regionCodes: ['220000'],
      requireMfa: true,
      mfaMethods: ['EMAIL']
    });

    expect(param.subjects).toEqual([]);
    expect(param.startTime).toBeUndefined();
    expect(param.endTime).toBeUndefined();
    expect(param.regionCodes).toEqual([]);
    expect(param.requireMfa).toBe(false);
    expect(param.mfaMethods).toEqual([]);
  });

  it('maps position subjects for saving and editing', () => {
    const param = toPolicySaveParam({
      name: '岗位策略',
      priority: 100,
      effect: 'ALLOW',
      userScope: 'CUSTOM',
      subjects: [{ subjectType: 'POSITION', subjectIds: ['p1', 'p2'] }],
      timeScope: 'UNLIMITED',
      regionScope: 'UNLIMITED'
    });
    expect(param.subjects).toEqual([
      { subjectType: 'POSITION', subjectId: 'p1' },
      { subjectType: 'POSITION', subjectId: 'p2' }
    ]);

    const values = toPolicyFormValues({
      id: 'policy-position',
      name: '岗位策略',
      priority: 100,
      effect: 'ALLOW',
      userScope: 'CUSTOM',
      subjects: [{ subjectType: 'POSITION', subjectId: 'p1' }]
    });
    expect(values.subjects).toEqual([{ subjectType: 'POSITION', subjectIds: ['p1'] }]);
  });

  it('groups persisted subjects by type for editing', () => {
    const values = toPolicyFormValues({
      id: 'policy-1',
      name: '策略 A',
      priority: 1,
      effect: 'ALLOW',
      userScope: 'CUSTOM',
      subjects: [
        { subjectType: 'USER', subjectId: 'u1' },
        { subjectType: 'USER', subjectId: 'u2' },
        { subjectType: 'USER_GROUP', subjectId: 'g1' }
      ],
      excludedUserIds: ['u3'],
      timeScope: 'CUSTOM',
      startTime: '2026-01-01T00:00:00Z',
      endTime: '2026-01-02T00:00:00Z',
      regionScope: 'OUTSIDE',
      regionCodes: ['220000'],
      requireMfa: true,
      mfaMethods: ['SMS', 'FINGERPRINT'],
      enabled: true
    });

    expect(values.subjects).toEqual([
      { subjectType: 'USER', subjectIds: ['u1', 'u2'] },
      { subjectType: 'USER_GROUP', subjectIds: ['g1'] }
    ]);
    expect(values.timeRange?.[0].toISOString()).toBe('2026-01-01T00:00:00.000Z');
    expect(values.regionCodes).toEqual(['220000']);
    expect(values.mfaMethods).toEqual(['SMS']);
  });
});
