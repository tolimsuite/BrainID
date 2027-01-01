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
 * Identity provider save request
 */
export interface IdentityProviderCreateParam {
    /**
     * Identity source type
     */
    'category': string;
    /**
     * Configuration JSON
     */
    'config': { [key: string]: object; };
    /**
     * Displayed
     */
    'displayed'?: boolean;
    /**
     * Identity provider name
     */
    'name': string;
    /**
     * Remark
     */
    'remark'?: string;
    /**
     * Provider
     */
    'type': string;
}
