/* tslint:disable */
/* eslint-disable */
/**
 * BrainID
 * BrainID identity and authorization API
 *
 * The version of the OpenAPI document: 0.1.14-ga
 *
 *
 * This file is part of the checked-in BrainID API client.
 * Do not edit the class manually.
 */



/**
 * Create User group request
 */
export interface UserGroupCreateParam {
    /**
     * User group code
     */
    'code': string;
    'filterRule'?: Record<string, unknown> | null;
    'groupType'?: 'static' | 'dynamic';
    /**
     * User group name
     */
    'name': string;
    /**
     * Remark
     */
    'remark'?: string;
}
