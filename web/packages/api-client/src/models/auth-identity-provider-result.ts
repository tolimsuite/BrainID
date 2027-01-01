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
 * Third-party identity provider
 */
export interface AuthIdentityProviderResult {
    /**
     * Authorization URI
     */
    'authorizationUri'?: string;
    /**
     * Provider category
     */
    'category'?: string;
    /**
     * CODE
     */
    'code'?: string;
    /**
     * Name
     */
    'name'?: string;
    /**
     * Provider
     */
    'type'?: string;
}
