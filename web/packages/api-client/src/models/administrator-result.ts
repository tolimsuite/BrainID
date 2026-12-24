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
 * Get administrator by ID
 */
export interface AdministratorResult {
    'authTotal'?: number;
    'avatar'?: string;
    'email'?: string;
    'emailVerified'?: boolean;
    'id'?: string;
    'initialized'?: boolean;
    'lastAuthIp'?: string;
    'lastAuthTime'?: string;
    'phone'?: string;
    'phoneVerified'?: boolean;
    'remark'?: string;
    'status'?: string;
    'username'?: string;
}
