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
 * Identity provider update request
 */
export interface IdpUpdateParam {
    /**
     * Configuration JSON
     */
    'config': { [key: string]: object; };
    /**
     * Displayed
     */
    'displayed'?: boolean;
    /**
     * ID
     */
    'id': string;
    /**
     * Name
     */
    'name': string;
    /**
     * Remark
     */
    'remark'?: string;
    /**
     * Platform
     */
    'type': string;
}
