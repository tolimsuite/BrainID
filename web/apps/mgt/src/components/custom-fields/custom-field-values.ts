import type { CustomFieldResult } from '@brainid/api-client';
import dayjs from 'dayjs';

export function normalizeCustomFieldsForSubmit(
  values: Record<string, unknown> | undefined,
  definitions: CustomFieldResult[]
): Record<string, unknown> {
  if (!values) {
    return {};
  }
  const definitionsByKey = new Map<string, CustomFieldResult>();
  for (const definition of definitions) {
    if (definition.key && definition.enabled) {
      definitionsByKey.set(definition.key, definition);
    }
  }
  const result: Record<string, unknown> = {};
  for (const [key, rawValue] of Object.entries(values)) {
    const definition = definitionsByKey.get(key);
    if (!definition || rawValue === undefined || rawValue === null) {
      continue;
    }
    if (typeof rawValue === 'string' && rawValue.trim() === '') {
      continue;
    }
    switch (definition.fieldType) {
      case 'NUMBER': {
        const numeric = typeof rawValue === 'number' ? rawValue : Number(rawValue);
        if (Number.isFinite(numeric)) {
          result[key] = numeric;
        }
        break;
      }
      case 'DATE': {
        if (dayjs.isDayjs(rawValue)) {
          if (rawValue.isValid()) {
            result[key] = rawValue.format('YYYY-MM-DD');
          }
        } else if (rawValue instanceof Date) {
          result[key] = dayjs(rawValue).format('YYYY-MM-DD');
        } else {
          result[key] = rawValue;
        }
        break;
      }
      case 'BOOLEAN': {
        result[key] =
          typeof rawValue === 'boolean' ? rawValue : rawValue === 'true' || rawValue === 1;
        break;
      }
      default:
        result[key] = rawValue;
    }
  }
  return result;
}

export function normalizeCustomFieldsForUpdate(
  values: Record<string, unknown> | undefined,
  existing: Record<string, unknown> | undefined,
  definitions: CustomFieldResult[]
): Record<string, unknown> {
  const normalized = normalizeCustomFieldsForSubmit(values, definitions);
  if (!existing) {
    return normalized;
  }
  for (const definition of definitions) {
    const key = definition.key;
    if (!key || !definition.enabled || definition.required) {
      continue;
    }
    const existingValue = existing[key];
    if (existingValue === undefined || existingValue === null || existingValue === '') {
      continue;
    }
    if (!(key in normalized)) {
      normalized[key] = null;
    }
  }
  return normalized;
}

export function customFieldsToFormValues(
  customFields: Record<string, unknown> | undefined,
  definitions: CustomFieldResult[]
): Record<string, unknown> {
  if (!customFields) {
    return {};
  }
  const result: Record<string, unknown> = {};
  for (const definition of definitions) {
    const key = definition.key;
    if (!key) {
      continue;
    }
    const value = customFields[key];
    if (value === undefined || value === null) {
      continue;
    }
    if (definition.fieldType === 'DATE') {
      const parsed = dayjs(value as string | number | Date);
      if (parsed.isValid()) {
        result[key] = parsed;
      }
      continue;
    }
    result[key] = value;
  }
  return result;
}
