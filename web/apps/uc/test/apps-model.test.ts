import { describe, expect, it } from 'vitest';

import {
  appDisplayName,
  appInitial,
  formatReviewedTime,
  resolveAccessStatus,
  resolveAuthorizationType,
  statusTagColor
} from '../src/modules/apps/model';

describe('app center model helpers', () => {
  it('prefers explicit access status from the backend', () => {
    expect(resolveAccessStatus({ accessStatus: 'pending' })).toBe('pending');
    expect(resolveAccessStatus({ accessStatus: 'rejected' })).toBe('rejected');
    expect(resolveAccessStatus({ accessStatus: 'authorized' })).toBe('authorized');
    expect(resolveAccessStatus({ accessStatus: 'apply' })).toBe('apply');
  });

  it('infers all-access apps as authorized and defaults to apply', () => {
    expect(resolveAccessStatus({ authorizationType: 'all_access' })).toBe('authorized');
    expect(resolveAccessStatus({ authorizationType: 'approval' })).toBe('apply');
    expect(resolveAccessStatus({})).toBe('apply');
  });

  it('validates authorization types', () => {
    expect(resolveAuthorizationType({ authorizationType: 'approval' })).toBe('approval');
    expect(resolveAuthorizationType({ authorizationType: 'other' as never })).toBeUndefined();
    expect(resolveAuthorizationType({})).toBeUndefined();
  });

  it('maps access statuses to tag colors', () => {
    expect(statusTagColor('authorized')).toBe('success');
    expect(statusTagColor('pending')).toBe('processing');
    expect(statusTagColor('rejected')).toBe('error');
    expect(statusTagColor('apply')).toBe('default');
  });

  it('derives display names and fallback initials', () => {
    expect(appDisplayName({ name: '  Portal  ', code: 'portal' })).toBe('Portal');
    expect(appDisplayName({ code: 'portal' })).toBe('portal');
    expect(appDisplayName({})).toBe('');
    expect(appInitial({ name: 'portal' })).toBe('P');
    expect(appInitial({ code: 'docs' })).toBe('D');
    expect(appInitial({})).toBe('-');
  });

  it('formats reviewed timestamps and preserves unparseable values', () => {
    expect(formatReviewedTime(undefined, 'zh-CN')).toBeUndefined();
    expect(formatReviewedTime('not-a-date', 'zh-CN')).toBe('not-a-date');
    const formatted = formatReviewedTime('2026-01-02T03:04:00Z', 'en-US');
    expect(formatted).toBeTruthy();
    expect(formatted).not.toBe('2026-01-02T03:04:00Z');
  });
});
