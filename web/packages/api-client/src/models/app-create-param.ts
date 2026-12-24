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
 * App save request
 */
export interface AppCreateParam {
    /**
     * App group
     */
    'groupIds'?: Array<string>;
    /**
     * App icon
     */
    'icon'?: string;
    /**
     * App name
     */
    'name': string;
    /**
     * Remark
     */
    'remark'?: string;
    /**
     * App template
     */
    'template': string;
}
