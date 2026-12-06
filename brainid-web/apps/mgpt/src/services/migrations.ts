import { authClient } from '../utils/client';
import { API_PREFIX } from '../utils/api-path';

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
  const response = await authClient.http.get<MigrationJobPage>(`${API_PREFIX}/migrations`, {
    params: { page, size }
  });
  return response.data;
}

export async function fetchMigrationJob(id: string): Promise<MigrationJobDetailView> {
  const response = await authClient.http.get<MigrationJobDetailView>(
    `${API_PREFIX}/migrations/${encodeURIComponent(id)}`
  );
  return response.data;
}

export async function createCsvMigrationJob(
  request: CsvMigrationRequest
): Promise<MigrationJobDetailView> {
  const form = new FormData();
  form.append('name', request.name);
  form.append('mapping', request.mapping);
  form.append('file', request.file);
  form.append('dryRun', request.dryRun ? 'true' : 'false');
  const response = await authClient.http.post<MigrationJobDetailView>(
    `${API_PREFIX}/migrations/csv`,
    form
  );
  return response.data;
}

export async function createJdbcMigrationJob(
  request: JdbcMigrationRequest
): Promise<MigrationJobDetailView> {
  const response = await authClient.http.post<MigrationJobDetailView>(
    `${API_PREFIX}/migrations/jdbc`,
    request
  );
  return response.data;
}

export async function startMigrationJob(
  id: string,
  password?: string
): Promise<MigrationJobDetailView> {
  const response = await authClient.http.post<MigrationJobDetailView>(
    `${API_PREFIX}/migrations/${encodeURIComponent(id)}/start`,
    password ? { password } : {}
  );
  return response.data;
}

export async function retryMigrationJob(
  id: string,
  password?: string
): Promise<MigrationJobDetailView> {
  const response = await authClient.http.post<MigrationJobDetailView>(
    `${API_PREFIX}/migrations/${encodeURIComponent(id)}/retry`,
    password ? { password } : {}
  );
  return response.data;
}

export async function cancelMigrationJob(id: string): Promise<MigrationJobDetailView> {
  const response = await authClient.http.post<MigrationJobDetailView>(
    `${API_PREFIX}/migrations/${encodeURIComponent(id)}/cancel`
  );
  return response.data;
}
