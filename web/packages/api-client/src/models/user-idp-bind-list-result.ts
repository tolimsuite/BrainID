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
 * User identity provider binding list response
 */
export interface UserIdpBindListResult {
    /**
     * Bind time
     */
    'bindTime'?: string;
    /**
     * id
     */
    'id'?: string;
    /**
     * Provider name
     */
    'idpName'?: string;
    /**
     * Provider category
     */
    'idpType'?: string;
    /**
     * open id
     */
    'openId'?: string;
}
