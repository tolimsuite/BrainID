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
 * Identity source sync history list
 */
export interface IdentitySourceSyncHistoryListResult {
    'batch'?: string;
    'createdCount'?: string;
    'deletedCount'?: string;
    'endTime'?: string;
    'id'?: string;
    'identitySourceId'?: string;
    'objectType'?: IdentitySourceSyncHistoryListResultObjectTypeEnum;
    'skippedCount'?: string;
    'spendTime'?: string;
    'startTime'?: string;
    'status'?: string;
    'triggerType'?: IdentitySourceSyncHistoryListResultTriggerTypeEnum;
    'updatedCount'?: string;
}

export const IdentitySourceSyncHistoryListResultObjectTypeEnum = {
    User: 'user',
    Organization: 'organization',
} as const;

export type IdentitySourceSyncHistoryListResultObjectTypeEnum = typeof IdentitySourceSyncHistoryListResultObjectTypeEnum[keyof typeof IdentitySourceSyncHistoryListResultObjectTypeEnum];
export const IdentitySourceSyncHistoryListResultTriggerTypeEnum = {
    Manual: 'manual',
    Job: 'job',
} as const;

export type IdentitySourceSyncHistoryListResultTriggerTypeEnum = typeof IdentitySourceSyncHistoryListResultTriggerTypeEnum[keyof typeof IdentitySourceSyncHistoryListResultTriggerTypeEnum];
