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
 * Identity source sync record list
 */
export interface IdentitySourceSyncRecordListResult {
    'actionType'?: IdentitySourceSyncRecordListResultActionTypeEnum;
    'desc'?: string;
    'id'?: string;
    'objectId'?: string;
    'objectName'?: string;
    'objectType'?: IdentitySourceSyncRecordListResultObjectTypeEnum;
    'status'?: string;
}

export const IdentitySourceSyncRecordListResultActionTypeEnum = {
    Insert: 'insert',
    Update: 'update',
    Delete: 'delete',
} as const;

export type IdentitySourceSyncRecordListResultActionTypeEnum = typeof IdentitySourceSyncRecordListResultActionTypeEnum[keyof typeof IdentitySourceSyncRecordListResultActionTypeEnum];
export const IdentitySourceSyncRecordListResultObjectTypeEnum = {
    User: 'user',
    Organization: 'organization',
} as const;

export type IdentitySourceSyncRecordListResultObjectTypeEnum = typeof IdentitySourceSyncRecordListResultObjectTypeEnum[keyof typeof IdentitySourceSyncRecordListResultObjectTypeEnum];
