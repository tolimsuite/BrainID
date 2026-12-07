import type { AxiosRequestConfig } from 'axios';

import { authClient } from '../utils/client';

export const API_PREFIX = '/apis/brainid.tolim.cn/v1alpha1';

export interface ApiPage<T> {
  page: number;
  size: number;
  total: number;
  totalPage: number;
  rows: T[];
}

export type CrudValues = Record<string, unknown>;

export interface CrudResourceService<T, C = CrudValues> {
  list(params?: Record<string, unknown>): Promise<ApiPage<T>>;
  get?(id: string): Promise<T>;
  create?(input: C): Promise<T>;
  update?(id: string, input: C): Promise<T>;
  remove?(id: string): Promise<void>;
}

export interface CrudServiceOptions {
  listMethod?: 'GET' | 'POST';
  createMethod?: 'GET' | 'POST';
  idPath?: (id: string) => string;
  listPath?: string;
  createPath?: string;
}

interface Envelope<T> {
  code?: number;
  message?: string;
  data?: T;
}

function request<T>(config: AxiosRequestConfig): Promise<T> {
  return authClient.http.request<T>(config).then((response) => response.data);
}

export function unwrapPayload<T>(payload: unknown): T {
  if (payload && typeof payload === 'object' && 'code' in payload) {
    const envelope = payload as Envelope<T>;
    if (typeof envelope.code === 'number' && envelope.code !== 0) {
      throw new Error(envelope.message || 'Request failed');
    }
    return envelope.data as T;
  }
  return payload as T;
}

export function toPage<T>(payload: unknown, fallbackSize = 20): ApiPage<T> {
  const data = unwrapPayload<Record<string, unknown>>(payload);
  if (Array.isArray(data)) {
    return {
      page: 1,
      size: data.length || fallbackSize,
      total: data.length,
      totalPage: 1,
      rows: data as T[]
    };
  }
  const source = (data ?? {}) as Record<string, unknown>;
  const rows = Array.isArray(source.rows) ? (source.rows as T[]) : [];
  const page = Number(source.page ?? 1) || 1;
  const explicitSize = Number(source.size ?? 0);
  const size = explicitSize > 0 ? explicitSize : fallbackSize;
  const recordsValue = source.records ?? source.total ?? rows.length;
  const total = Number(recordsValue) || 0;
  const explicitTotalPage = Number(source.totalPage ?? 0);
  const totalPage =
    explicitTotalPage > 0 ? explicitTotalPage : Math.max(1, Math.ceil(total / Math.max(size, 1)));
  return { page, size, total, totalPage, rows };
}

export function apiGet<T>(path: string, params?: Record<string, unknown>): Promise<T> {
  return request<T>({ method: 'GET', url: `${API_PREFIX}${path}`, params });
}

export function apiPost<T>(
  path: string,
  data?: unknown,
  params?: Record<string, unknown>
): Promise<T> {
  return request<T>({ method: 'POST', url: `${API_PREFIX}${path}`, data, params });
}

export function apiPut<T>(
  path: string,
  data?: unknown,
  params?: Record<string, unknown>
): Promise<T> {
  return request<T>({ method: 'PUT', url: `${API_PREFIX}${path}`, data, params });
}

export function apiDelete<T>(path: string, params?: Record<string, unknown>): Promise<T> {
  return request<T>({ method: 'DELETE', url: `${API_PREFIX}${path}`, params });
}

export function createCrudService<T, C = CrudValues>(
  basePath: string,
  options: CrudServiceOptions = {}
): CrudResourceService<T, C> {
  const listPath = options.listPath ?? basePath;
  const createPath = options.createPath ?? basePath;
  const idPath = options.idPath ?? ((id: string) => `${basePath}/${encodeURIComponent(id)}`);

  return {
    async list(params = {}) {
      const payload =
        options.listMethod === 'POST'
          ? await apiPost<unknown>(listPath, params)
          : await apiGet<unknown>(listPath, params);
      return toPage<T>(payload);
    },
    async get(id) {
      return unwrapPayload<T>(await apiGet<unknown>(idPath(id)));
    },
    async create(input) {
      const payload =
        options.createMethod === 'GET'
          ? await apiGet<unknown>(createPath)
          : await apiPost<unknown>(createPath, input);
      return unwrapPayload<T>(payload);
    },
    async update(id, input) {
      return unwrapPayload<T>(await apiPut<unknown>(idPath(id), input));
    },
    async remove(id) {
      await apiDelete<unknown>(idPath(id));
    }
  };
}

export function parseNumber(value: unknown, fallback = 0): number {
  const parsed = Number(value);
  return Number.isFinite(parsed) ? parsed : fallback;
}

export function optionalNumber(value: unknown): number | undefined {
  if (value === undefined || value === null || value === '') {
    return undefined;
  }
  const parsed = Number(value);
  return Number.isFinite(parsed) ? parsed : undefined;
}

export function optionalString(value: unknown): string | undefined {
  if (typeof value !== 'string') {
    return undefined;
  }
  const trimmed = value.trim();
  return trimmed || undefined;
}

export function parseJson(value: unknown): unknown {
  if (typeof value !== 'string' || !value.trim()) {
    return undefined;
  }
  return JSON.parse(value);
}

export function toIsoDateTime(value: unknown): string | undefined {
  if (typeof value !== 'string' || !value.trim()) {
    return undefined;
  }
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? undefined : date.toISOString();
}
