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
 * Merge user request
 */
export interface UserMergeParam {
    /**
     * Source user ID; the account will be deleted after merging
     */
    'sourceUserId': string;
    /**
     * Target user ID; the account will be kept
     */
    'targetUserId': string;
}
