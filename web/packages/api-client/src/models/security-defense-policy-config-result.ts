/* tslint:disable */
/* eslint-disable */
/**
 * BrainID
 * BrainID identity and authorization API
 *
 * The version of the OpenAPI document: 0.1.10-ga
 *
 *
 * This file is part of the checked-in BrainID API client.
 * Do not edit the class manually.
 */



/**
 * Get security policy
 */
export interface SecurityDefensePolicyConfigResult {
    'autoUnlockTime'?: number;
    'contentSecurityPolicy'?: string;
    'loginFailureCount'?: number;
    'loginFailureDuration'?: number;
}
