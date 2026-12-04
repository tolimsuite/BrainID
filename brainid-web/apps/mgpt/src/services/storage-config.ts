import { authClient } from '../utils/client';

const API_PREFIX = '/apis/brainid.tolim.cn/v1alpha1';

export type StorageConfig = {
  type: string;
  endpoint: string;
  bucket: string;
  region: string;
  accessKey: string;
  secretConfigured: boolean;
  pathStyleAccess: boolean;
  updatedBy?: string;
  updatedAt?: string;
};

export type StorageConfigUpdate = {
  type: string;
  endpoint: string;
  bucket: string;
  region: string;
  accessKey: string;
  secretKey?: string;
  pathStyleAccess: boolean;
};

export type StorageTestResult = {
  success: boolean;
  message?: string;
};

type Envelope<T> = {
  code: number;
  message?: string | null;
  data?: T | null;
};

function requireSuccess(envelope: Envelope<unknown>, fallback: string): void {
  if (envelope.code !== 0) {
    throw new Error(envelope.message || fallback);
  }
}

function requireData<T>(envelope: Envelope<T>, fallback: string): T {
  requireSuccess(envelope, fallback);
  if (envelope.data === undefined || envelope.data === null) {
    throw new Error(envelope.message || fallback);
  }
  return envelope.data;
}

export async function fetchStorageConfig(): Promise<StorageConfig> {
  const response = await authClient.http.get<Envelope<StorageConfig>>(
    `${API_PREFIX}/config/storage/get`
  );
  return requireData(response.data, 'Storage configuration request failed');
}

export async function updateStorageConfig(request: StorageConfigUpdate): Promise<void> {
  const response = await authClient.http.put<Envelope<void>>(
    `${API_PREFIX}/config/storage/update`,
    request
  );
  requireSuccess(response.data, 'Storage configuration could not be saved');
}

export async function testStorageConfig(request: StorageConfigUpdate): Promise<StorageTestResult> {
  const response = await authClient.http.post<Envelope<StorageTestResult>>(
    `${API_PREFIX}/config/storage/test`,
    request
  );
  return requireData(response.data, 'Storage connection test failed');
}
