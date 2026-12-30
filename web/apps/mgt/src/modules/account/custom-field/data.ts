import type { CustomFieldResult } from '@brainid/api-client';

import type { CustomFieldScope, CustomFieldType } from '@/components/custom-fields';

export type CustomField = CustomFieldResult;

export interface CustomFieldListQuery {
  current?: number;
  pageSize?: number;
  scope?: CustomFieldScope;
  enabled?: boolean;
  keyword?: string;
}

export interface CustomFieldFormValues {
  scope?: CustomFieldScope;
  key?: string;
  label?: string;
  fieldType?: CustomFieldType;
  required?: boolean;
  options?: string[];
  enabled?: boolean;
  sort?: number;
  remark?: string;
}

export const CUSTOM_FIELD_SCOPES: CustomFieldScope[] = ['USER', 'ORGANIZATION'];

export const CUSTOM_FIELD_TYPES: CustomFieldType[] = [
  'TEXT',
  'NUMBER',
  'DATE',
  'BOOLEAN',
  'SELECT'
];

export function toCustomFieldFormValues(record: CustomFieldResult): CustomFieldFormValues {
  return {
    scope: record.scope,
    key: record.key,
    label: record.label,
    fieldType: record.fieldType,
    required: record.required,
    options: record.options ?? [],
    enabled: record.enabled,
    sort: record.sort,
    remark: record.remark
  };
}
