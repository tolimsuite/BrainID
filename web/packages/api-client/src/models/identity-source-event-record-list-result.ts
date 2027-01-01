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
 * Identity source event record list
 */
export interface IdentitySourceEventRecordListResult {
    'actionType'?: IdentitySourceEventRecordListResultActionTypeEnum;
    'eventTime'?: string;
    'id'?: string;
    'objectId'?: string;
    'objectName'?: string;
    'objectType'?: IdentitySourceEventRecordListResultObjectTypeEnum;
    'status'?: IdentitySourceEventRecordListResultStatusEnum;
}

export const IdentitySourceEventRecordListResultActionTypeEnum = {
    Insert: 'insert',
    Update: 'update',
    Delete: 'delete',
} as const;

export type IdentitySourceEventRecordListResultActionTypeEnum = typeof IdentitySourceEventRecordListResultActionTypeEnum[keyof typeof IdentitySourceEventRecordListResultActionTypeEnum];
export const IdentitySourceEventRecordListResultObjectTypeEnum = {
    User: 'user',
    Organization: 'organization',
} as const;

export type IdentitySourceEventRecordListResultObjectTypeEnum = typeof IdentitySourceEventRecordListResultObjectTypeEnum[keyof typeof IdentitySourceEventRecordListResultObjectTypeEnum];
export const IdentitySourceEventRecordListResultStatusEnum = {
    Success: 'success',
    Fail: 'fail',
    Skip: 'skip',
    Pending: 'pending',
} as const;

export type IdentitySourceEventRecordListResultStatusEnum = typeof IdentitySourceEventRecordListResultStatusEnum[keyof typeof IdentitySourceEventRecordListResultStatusEnum];
