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
 * Security basic settings save request
 */
export interface SecurityBasicSaveParam {
    /**
     * Remember-me validity seconds
     */
    'rememberMeValidTime'?: number;
    'sessionMaximum'?: number;
    'sessionValidTime'?: number;
    'verifyCodeValidTime'?: number;
}
