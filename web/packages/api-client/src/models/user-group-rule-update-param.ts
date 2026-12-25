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
 * Update user group filter rule request
 */
export interface UserGroupRuleUpdateParam {
    /**
     * Filter rule definition
     */
    'filterRule': Record<string, unknown>;
    /**
     * User group ID
     */
    'id': string;
}
