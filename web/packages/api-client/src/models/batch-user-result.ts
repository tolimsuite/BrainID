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
 * Batch user query response
 */
export interface BatchUserResult {
    'address'?: string;
    'authTotal'?: string;
    'avatar'?: string;
    'createTime'?: string;
    'dataOrigin'?: string;
    'email'?: string;
    'emailVerified'?: boolean;
    'expireDate'?: string;
    'externalId'?: string;
    'fullName'?: string;
    'id'?: string;
    'idCard'?: string;
    'lastAuthIp'?: string;
    'lastAuthTime'?: string;
    'nickName'?: string;
    'phone'?: string;
    'phoneVerified'?: boolean;
    'remark'?: string;
    'status'?: string;
    'updateTime'?: string;
    /**
     * User type
     */
    'userType'?: string;
    'username'?: string;
}
