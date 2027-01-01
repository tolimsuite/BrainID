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



// May contain unused imports in some cases
// @ts-ignore
import type { PositionResult } from './position-result';

/**
 * User response by ID
 */
export interface UserResult {
    'address'?: string;
    'authTotal'?: string;
    'avatar'?: string;
    'createTime'?: string;
    /**
     * Custom fields
     */
    'customFields'?: Record<string, unknown>;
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
    /**
     * Positions
     */
    'positions'?: Array<PositionResult>;
    'remark'?: string;
    'status'?: string;
    'updateTime'?: string;
    /**
     * User type
     */
    'userType'?: string;
    'username'?: string;
}
