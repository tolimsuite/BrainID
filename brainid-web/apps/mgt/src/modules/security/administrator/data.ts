import type { AdministratorListResult } from '@brainid/api-client';

export type Administrator = AdministratorListResult;

export interface AdministratorListQuery {
  current?: number;
  pageSize?: number;
  username?: string;
  phone?: string;
  email?: string;
}

export interface AdministratorCreateValues {
  username: string;
  password: string;
  phone?: string;
  email?: string;
  remark?: string;
}

export interface AdministratorUpdateValues {
  id: string;
  phone?: string;
  email?: string;
  remark?: string;
}
