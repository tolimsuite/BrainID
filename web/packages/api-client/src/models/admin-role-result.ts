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


/**
 * Administrator role
 */
export interface AdminRoleResult {
    /**
     * Whether the role is built in
     */
    'builtin'?: boolean;
    /**
     * Role code
     */
    'code'?: string;
    /**
     * Created time
     */
    'createTime'?: string;
    /**
     * Role description
     */
    'description'?: string;
    /**
     * Enabled
     */
    'enabled'?: boolean;
    /**
     * Role ID
     */
    'id'?: string;
    /**
     * Role name
     */
    'name'?: string;
    /**
     * Permission codes
     */
    'permissions'?: Array<string>;
    /**
     * Updated time
     */
    'updateTime'?: string;
}
