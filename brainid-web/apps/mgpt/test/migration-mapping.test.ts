import { describe, expect, it } from 'vitest';

import {
  DEFAULT_MIGRATION_MAPPING,
  validateMigrationMapping
} from '../src/utils/migration-mapping';

describe('validateMigrationMapping', () => {
  it('accepts the default mapping shipped with the form', () => {
    expect(validateMigrationMapping(DEFAULT_MIGRATION_MAPPING)).toBeNull();
  });

  it('rejects values that are not a JSON object', () => {
    expect(validateMigrationMapping('not-json')).toBe('invalid');
    expect(validateMigrationMapping('[]')).toBe('invalid');
    expect(validateMigrationMapping('null')).toBe('invalid');
  });

  it('rejects mappings without a users section', () => {
    expect(validateMigrationMapping('{"organizations":{"orgCode":"code"}}')).toBe('invalid');
    expect(validateMigrationMapping('{"users":[]}')).toBe('invalid');
  });

  it('requires a source column for users.username', () => {
    expect(validateMigrationMapping('{"users":{"username":"  "}}')).toBe('usernameRequired');
    expect(validateMigrationMapping('{"users":{"email":"mail"}}')).toBe('usernameRequired');
  });

  it('accepts a full mapping with users, organizations and groups', () => {
    const mapping = JSON.stringify({
      users: { username: 'login', email: 'mail', displayName: 'name' },
      organizations: { orgCode: 'code', orgName: 'name', parentCode: 'parent' },
      groups: { groupCode: 'code', groupName: 'name' }
    });

    expect(validateMigrationMapping(mapping)).toBeNull();
  });
});
