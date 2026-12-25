/* tslint:disable */
/* eslint-disable */
/**
 * BrainID
 * BrainID identity and authorization API
 *
 * The version of the OpenAPI document: 0.1.11-ga
 *
 *
 * This file is part of the checked-in BrainID API client.
 * Do not edit the class manually.
 */



/**
 * Dynamic user group refresh result
 */
export interface UserGroupRefreshResult {
    /**
     * Number of members added
     */
    'added'?: number;
    /**
     * Last refresh time
     */
    'lastRefreshTime'?: string | null;
    /**
     * Number of members removed
     */
    'removed'?: number;
    /**
     * Number of members matched
     */
    'total'?: number;
}
