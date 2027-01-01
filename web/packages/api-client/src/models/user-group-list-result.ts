/* tslint:disable */
/* eslint-disable */
/**
 * BrainID
 * BrainID identity and authorization API
 *
 * The version of the OpenAPI document: 1.0.1.1+R2027
 *
 *
 * This file is part of the checked-in BrainID API client.
 * Do not edit the class manually.
 */



import type { UserGroupRefreshStatus } from './user-group-refresh-status';

/**
 * Query user group list
 */
export interface UserGroupListResult {
    'code'?: string;
    'createTime'?: string;
    'enabled'?: boolean;
    'filterRule'?: Record<string, unknown> | null;
    'groupType'?: 'static' | 'dynamic';
    'id'?: string;
    'lastRefreshTime'?: string | null;
    'memberCount'?: number;
    'name'?: string;
    'refreshError'?: string | null;
    'refreshStatus'?: UserGroupRefreshStatus;
    'remark'?: string;
}
