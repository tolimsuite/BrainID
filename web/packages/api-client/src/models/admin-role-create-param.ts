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
 * Create administrator role parameters
 */
export interface AdminRoleCreateParam {
    /**
     * Role code
     */
    'code': string;
    /**
     * Role description
     */
    'description'?: string;
    /**
     * Role name
     */
    'name': string;
    /**
     * Permission codes
     */
    'permissionCodes'?: Array<string>;
}
