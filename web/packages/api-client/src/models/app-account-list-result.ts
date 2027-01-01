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
 * App account list response
 */
export interface AppAccountListResult {
    /**
     * Account name
     */
    'account'?: string;
    /**
     * App ID
     */
    'appId'?: string;
    /**
     * App name
     */
    'appName'?: string;
    /**
     * App protocol
     */
    'appProtocol'?: string;
    /**
     * App template
     */
    'appTemplate'?: string;
    /**
     * App type
     */
    'appType'?: string;
    /**
     * Added time
     */
    'createTime'?: string;
    /**
     * Default
     */
    'defaulted'?: boolean;
    /**
     * id
     */
    'id'?: string;
    /**
     * User ID
     */
    'userId'?: string;
    /**
     * User name
     */
    'username'?: string;
}
