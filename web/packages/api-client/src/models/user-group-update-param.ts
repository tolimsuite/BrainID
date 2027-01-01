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
 * Update User group request
 */
export interface UserGroupUpdateParam {
    /**
     * User group code
     */
    'code': string;
    /**
     * User group ID
     */
    'id': string;
    /**
     * User group name
     */
    'name': string;
    /**
     * Remark
     */
    'remark'?: string;
}
