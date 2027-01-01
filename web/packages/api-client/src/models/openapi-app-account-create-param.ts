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
 * Create app account request
 */
export interface OpenapiAppAccountCreateParam {
    /**
     * Account name
     */
    'account': string;
    /**
     * Application ID
     */
    'appId': string;
    /**
     * Default
     */
    'defaulted'?: boolean;
    /**
     * User ID
     */
    'userId': string;
}
