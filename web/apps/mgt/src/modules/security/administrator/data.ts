import type { AdministratorListResult } from '@brainid/api-client';

export type Administrator = AdministratorListResult;

export interface AdministratorListQuery {
  current?: number;
  pageSize?: number;
  username?: string;
  fullName?: string;
  phone?: string;
  email?: string;
}

export interface AdministratorCreateValues {
  userId: string;
  roleIds?: string[];
}

export interface AdministratorAssignRolesValues {
  userId: string;
  roleIds: string[];
}

export interface AdministratorUpdateValues {
  id: string;
  fullName?: string;
  phone?: string;
  email?: string;
  remark?: string;
}
