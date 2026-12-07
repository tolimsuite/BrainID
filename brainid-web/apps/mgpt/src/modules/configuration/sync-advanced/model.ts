import type { SyncMapping } from '../../../services/sync-admin';

export const EMPTY_MAPPING: SyncMapping = {
  name: '',
  objectType: 'user',
  targetField: '',
  targetFieldName: '',
  sourceField: '',
  sourceFieldName: '',
  description: ''
};

export const MAPPING_FIELDS = [
  ['name', 'common.name'],
  ['objectType', 'syncAdmin.mappings.columns.objectType'],
  ['targetField', 'syncAdmin.mappings.columns.targetField'],
  ['targetFieldName', 'syncAdmin.mappings.columns.targetFieldName'],
  ['sourceField', 'syncAdmin.mappings.columns.sourceField'],
  ['sourceFieldName', 'syncAdmin.mappings.columns.sourceFieldName']
] as const;
