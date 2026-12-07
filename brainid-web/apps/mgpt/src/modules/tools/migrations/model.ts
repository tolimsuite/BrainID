import type { MigrationMappingView, MigrationRunSummary } from '../../../services/migrations';
import {
  DEFAULT_MIGRATION_MAPPING,
  validateMigrationMapping
} from '../../../utils/migration-mapping';

export const PAGE_SIZES = [10, 20, 50];
export const STATUS_PENDING = 'PENDING';
export const STATUS_RUNNING = 'RUNNING';
export const STATUS_COMPLETED = 'COMPLETED';
export const STATUS_FAILED = 'FAILED';

export type SourceType = 'CSV' | 'JDBC';
export type RunMode = 'start' | 'retry';

export type Translate = (key: string) => string;

export type CreateFormState = {
  name: string;
  mapping: string;
  dryRun: boolean;
  csvFile: File | null;
  jdbcUrl: string;
  jdbcDriver: string;
  jdbcUsername: string;
  jdbcQuery: string;
  jdbcTable: string;
};

export function emptyCreateForm(): CreateFormState {
  return {
    name: '',
    mapping: DEFAULT_MIGRATION_MAPPING,
    dryRun: false,
    csvFile: null,
    jdbcUrl: '',
    jdbcDriver: '',
    jdbcUsername: '',
    jdbcQuery: '',
    jdbcTable: ''
  };
}

export function statusTone(status: string): 'neutral' | 'success' | 'warning' | 'danger' | 'info' {
  switch (status) {
    case STATUS_PENDING:
      return 'warning';
    case STATUS_RUNNING:
      return 'info';
    case STATUS_COMPLETED:
      return 'success';
    case STATUS_FAILED:
      return 'danger';
    default:
      return 'neutral';
  }
}

export function summaryCounts(summary: MigrationRunSummary | undefined): string {
  if (!summary) {
    return '—';
  }
  return `${summary.succeeded}/${summary.total}`;
}

export type MappingEntry = {
  section: 'users' | 'organizations' | 'groups';
  target: string;
  source: string;
};

export function mappingEntries(mapping: MigrationMappingView | undefined): MappingEntry[] {
  if (!mapping) {
    return [];
  }
  return (['users', 'organizations', 'groups'] as const).flatMap((section) =>
    (mapping[section] ?? []).map((entry) => ({
      section,
      target: entry.target,
      source: entry.source
    }))
  );
}

export function validateCreateForm(
  form: CreateFormState,
  sourceType: SourceType,
  translate: Translate
): string | null {
  if (!form.name.trim()) {
    return translate('migrations.form.nameRequired');
  }
  if (sourceType === 'CSV' && !form.csvFile) {
    return translate('migrations.form.fileRequired');
  }
  if (sourceType === 'JDBC') {
    if (!form.jdbcUrl.trim()) {
      return translate('migrations.form.jdbcUrlRequired');
    }
    if (!form.jdbcDriver.trim()) {
      return translate('migrations.form.jdbcDriverRequired');
    }
    if (!form.jdbcUsername.trim()) {
      return translate('migrations.form.jdbcUsernameRequired');
    }
    if (!form.jdbcQuery.trim() && !form.jdbcTable.trim()) {
      return translate('migrations.form.jdbcQueryRequired');
    }
  }
  const mappingError = validateMigrationMapping(form.mapping);
  if (mappingError === 'usernameRequired') {
    return translate('migrations.form.mappingUsernameRequired');
  }
  if (mappingError) {
    return translate('migrations.form.mappingInvalid');
  }
  return null;
}
