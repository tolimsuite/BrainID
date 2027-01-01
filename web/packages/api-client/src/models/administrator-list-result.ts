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


// May contain unused imports in some cases
// @ts-ignore
import type { AdminRoleBrief } from './admin-role-brief';

/**
 * Administrator list response
 */
export interface AdministratorListResult {
    'authTotal'?: number;
    'avatar'?: string;
    'email'?: string;
    'emailVerified'?: boolean;
    'fullName'?: string;
    'id'?: string;
    'initialized'?: boolean;
    'lastAuthIp'?: string;
    'lastAuthTime'?: string;
    'phone'?: string;
    'phoneVerified'?: boolean;
    'remark'?: string;
    /**
     * Administrator role IDs
     */
    'roleIds'?: Array<string>;
    /**
     * Administrator roles
     */
    'roles'?: Array<AdminRoleBrief>;
    'status'?: string;
    'updateTime'?: string;
    'username'?: string;
}
