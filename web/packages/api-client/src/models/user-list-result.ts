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
 * User page response
 */
export interface UserListResult {
    'authTotal'?: number;
    'avatar'?: string;
    'dataOrigin'?: string;
    'email'?: string;
    'emailVerified'?: boolean;
    'fullName'?: string;
    'id'?: string;
    'lastAuthTime'?: string;
    'lastUpdatePasswordTime'?: string;
    'orgDisplayPath'?: string;
    'phone'?: string;
    'phoneVerified'?: boolean;
    'status'?: string;
    /**
     * User type
     */
    'userType'?: string;
    'username'?: string;
}
