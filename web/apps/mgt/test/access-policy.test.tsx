import { describe, expect, it } from 'vitest';

import { toAccessPolicySubjectIds } from '../src/modules/app/app-detail/components/access-policy/access-policy';

describe('toAccessPolicySubjectIds', () => {
  it('submits only the selected organization from a cascader path', () => {
    expect(toAccessPolicySubjectIds('ORGANIZATION', ['root', 'rd', 'rd-web'])).toEqual([
      'rd-web'
    ]);
  });

  it('does not authorize ancestors when a single organization is selected', () => {
    expect(toAccessPolicySubjectIds('ORGANIZATION', ['root', 'rd'])).toEqual(['rd']);
  });

  it('preserves every selected user and user group id', () => {
    expect(toAccessPolicySubjectIds('USER', ['u1', 'u2'])).toEqual(['u1', 'u2']);
    expect(toAccessPolicySubjectIds('USER_GROUP', ['g1'])).toEqual(['g1']);
  });

  it('preserves every selected position id', () => {
    expect(toAccessPolicySubjectIds('POSITION', ['p1', 'p2'])).toEqual(['p1', 'p2']);
  });

  it('returns no organization ids when the cascader is empty', () => {
    expect(toAccessPolicySubjectIds('ORGANIZATION', undefined)).toEqual([]);
    expect(toAccessPolicySubjectIds('ORGANIZATION', [])).toEqual([]);
  });
});
