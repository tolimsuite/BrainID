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
 * Update Administrator request
 */
export interface AdministratorUpdateParam {
    /**
     * Avatar URL
     */
    'avatar'?: string;
    /**
     * Email
     */
    'email'?: string;
    /**
     * Full name
     */
    'fullName'?: string;
    'id': string;
    /**
     * Phone number
     */
    'phone'?: string;
    /**
     * Remark
     */
    'remark'?: string;
}
