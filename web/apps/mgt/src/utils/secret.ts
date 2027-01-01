/**
 * Placeholder returned by write-only secret fields from configuration read endpoints.
 * Must stay in sync with the backend `SECRET_MASK` constant.
 */
export const SECRET_MASK = '********';

export const SMS_SECRET_FIELDS = ['accessKeySecret', 'secretKey'] as const;

export const STORAGE_SECRET_FIELDS = [
  'accessKeySecret',
  'secretKey',
  'secretAccessKey'
] as const;

export const IDENTITY_SOURCE_SECRET_FIELDS = [
  'appSecret',
  'aesKey',
  'token',
  'encryptKey',
  'verificationToken'
] as const;

/** Empty and masked values mean "keep the stored secret unchanged". */
export function isUnchangedSecret(value?: string | null): boolean {
  const trimmed = (value ?? '').trim();
  return trimmed === '' || trimmed === SECRET_MASK;
}

/** Returns the trimmed secret for submission, or undefined when the stored value should be kept. */
export function secretForSubmit(value?: string | null): string | undefined {
  if (isUnchangedSecret(value)) {
    return undefined;
  }
  return (value ?? '').trim();
}

/** Removes secret fields from a form object so they are omitted from the request payload. */
export function omitUnchangedSecrets<T extends Record<string, unknown>>(
  values: T,
  fields: readonly string[]
): T {
  const result: Record<string, unknown> = { ...values };
  for (const field of fields) {
    if (!(field in result)) {
      continue;
    }
    const next = secretForSubmit(result[field] as string | undefined);
    if (next === undefined) {
      delete result[field];
    } else {
      result[field] = next;
    }
  }
  return result as T;
}

/** Clears stored secret placeholders from values loaded into a form. */
export function clearLoadedSecrets<T extends Record<string, unknown>>(
  values: T | undefined,
  fields: readonly string[]
): T {
  const result: Record<string, unknown> = { ...(values ?? {}) };
  for (const field of fields) {
    if (field in result) {
      const value = result[field];
      if (typeof value === 'string' && isUnchangedSecret(value)) {
        delete result[field];
      }
    }
  }
  return result as T;
}
