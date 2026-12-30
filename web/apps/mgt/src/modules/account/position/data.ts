import type { PositionResult } from '@brainid/api-client';

export interface PositionListQuery {
  current?: number;
  pageSize?: number;
  name?: string;
  code?: string;
  enabled?: boolean;
}

export interface PositionMemberQuery {
  current?: number;
  pageSize?: number;
  fullName?: string;
  keyword?: string;
}

export interface PositionFormValues {
  name?: string;
  code?: string;
  sort?: number;
  enabled?: boolean;
  remark?: string;
}

export type PositionEditing = PositionResult | 'create';

export const POSITION_DEFAULT_SORT = 100;
