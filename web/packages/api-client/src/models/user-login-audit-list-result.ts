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
 * User login audit response
 */
export interface UserLoginAuditListResult {
    'appName'?: string;
    'browser'?: string;
    'clientIp'?: string;
    'eventStatus'?: UserLoginAuditListResultEventStatusEnum;
    'eventTime'?: string;
    'id'?: string;
    'location'?: string;
    'platform'?: string;
}

export const UserLoginAuditListResultEventStatusEnum = {
    Success: 'success',
    Fail: 'fail',
} as const;

export type UserLoginAuditListResultEventStatusEnum = typeof UserLoginAuditListResultEventStatusEnum[keyof typeof UserLoginAuditListResultEventStatusEnum];
