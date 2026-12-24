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
 * Get social identity providers
 */
export interface IdentityProviderResult {
    'config'?: object;
    'displayed'?: boolean;
    'id'?: string;
    'name'?: string;
    'redirectUri'?: string;
    'remark'?: string;
    'type'?: string;
}
