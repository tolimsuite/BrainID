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
 * Group list response
 */
export interface MgtAppGroupListResult {
    'appCount'?: number;
    'code'?: string;
    'createTime'?: string;
    'id'?: string;
    'name'?: string;
    'remark'?: string;
    'type'?: MgtAppGroupListResultTypeEnum;
}

export const MgtAppGroupListResultTypeEnum = {
    Default: 'default',
    Custom: 'custom',
} as const;

export type MgtAppGroupListResultTypeEnum = typeof MgtAppGroupListResultTypeEnum[keyof typeof MgtAppGroupListResultTypeEnum];
