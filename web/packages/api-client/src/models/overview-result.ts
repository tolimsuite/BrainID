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
 * Overview summary response
 */
export interface OverviewResult {
    /**
     * App count
     */
    'appCount'?: string;
    /**
     * Identity provider count
     */
    'idpCount'?: string;
    /**
     * Today authentication count
     */
    'todayAuthnCount'?: string;
    /**
     * User count
     */
    'userCount'?: string;
}
