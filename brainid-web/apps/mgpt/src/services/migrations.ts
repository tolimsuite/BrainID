import { DefaultApi } from '@brainid/api-client';

import { authClient } from '../utils/client';

const defaultApi = new DefaultApi(undefined, '', authClient.http);

export interface MigrationRunSummary {
  total: number;
  succeeded: number;
  skipped: number;
  failed: number;
  dryRun: boolean;
  messages: string[];
}

export interface MigrationJobView {
  id: string;
  name: string;
  sourceType: string;
  status: string;
  summary?: MigrationRunSummary;
  createdBy?: string;
  createdDate?: string;
  startedDate?: string;
  completedDate?: string;
}

export interface MigrationJobPage {
  page: number;
  total: number;
  totalPage: number;
  records: number;
  rows: MigrationJobView[];
}

export interface MigrationColumnMapping {
  target: string;
  source: string;
}

export interface MigrationMappingView {
  users?: MigrationColumnMapping[];
  organizations?: MigrationColumnMapping[];
  groups?: MigrationColumnMapping[];
}

export interface MigrationSourceView {
  fileName?: string;
  driverClass?: string;
  url?: string;
  username?: string;
  query?: string;
}

export interface MigrationJobDetailView extends MigrationJobView {
  dryRun: boolean;
  source?: MigrationSourceView;
  mapping?: MigrationMappingView;
}

export interface CsvMigrationRequest {
  name: string;
  mapping: string;
  file: File;
  dryRun?: boolean;
}

export interface JdbcMigrationRequest {
  name: string;
  url: string;
  driverClass: string;
  username: string;
  query?: string;
  table?: string;
  mapping: string;
  dryRun?: boolean;
}

export async function fetchMigrationJobs(page = 1, size = 20): Promise<MigrationJobPage> {
  const response = await defaultApi.getMigrations({ currentUser: {}, page, size });
  return response.data as MigrationJobPage;
}

export async function fetchMigrationJob(id: string): Promise<MigrationJobDetailView> {
  const response = await defaultApi.getMigrationsById({ id, currentUser: {} });
  return response.data as MigrationJobDetailView;
}

export async function createCsvMigrationJob(
  request: CsvMigrationRequest
): Promise<MigrationJobDetailView> {
  const response = await defaultApi.postMigrationsCsv({
    name: request.name,
    mapping: request.mapping,
    file: request.file,
    dryRun: request.dryRun ? true : false
  });
  return response.data as MigrationJobDetailView;
}

export async function createJdbcMigrationJob(
  request: JdbcMigrationRequest
): Promise<MigrationJobDetailView> {
  const response = await defaultApi.postMigrationsJdbc({
    currentUser: {},
    jdbcMigrationRequest: request
  });
  return response.data as MigrationJobDetailView;
}

export async function startMigrationJob(
  id: string,
  password?: string
): Promise<MigrationJobDetailView> {
  const response = await defaultApi.postMigrationsByIdStart({
    id,
    currentUser: {},
    runRequest: password ? { password } : {}
  });
  return response.data as MigrationJobDetailView;
}

export async function retryMigrationJob(
  id: string,
  password?: string
): Promise<MigrationJobDetailView> {
  const response = await defaultApi.postMigrationsByIdRetry({
    id,
    currentUser: {},
    runRequest: password ? { password } : {}
  });
  return response.data as MigrationJobDetailView;
}

export async function cancelMigrationJob(id: string): Promise<MigrationJobDetailView> {
  const response = await defaultApi.postMigrationsByIdCancel({ id, currentUser: {} });
  return response.data as MigrationJobDetailView;
}
