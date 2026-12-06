export const DEFAULT_MIGRATION_MAPPING = JSON.stringify(
  {
    users: {
      username: 'username'
    }
  },
  null,
  2
);

export type MigrationMappingValidation = 'invalid' | 'usernameRequired' | null;

export function validateMigrationMapping(value: string): MigrationMappingValidation {
  let parsed: unknown;
  try {
    parsed = JSON.parse(value);
  } catch {
    return 'invalid';
  }
  if (typeof parsed !== 'object' || parsed === null || Array.isArray(parsed)) {
    return 'invalid';
  }
  const users = (parsed as { users?: unknown }).users;
  if (typeof users !== 'object' || users === null || Array.isArray(users)) {
    return 'invalid';
  }
  const username = (users as { username?: unknown }).username;
  if (typeof username !== 'string' || !username.trim()) {
    return 'usernameRequired';
  }
  return null;
}
