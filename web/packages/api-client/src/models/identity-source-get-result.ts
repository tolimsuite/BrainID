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
 * Identity source details
 */
export interface IdentitySourceGetResult {
    'code'?: string;
    'configured'?: boolean;
    'createTime'?: string;
    'enabled'?: boolean;
    'id'?: string;
    'name'?: string;
    'provider'?: IdentitySourceGetResultProviderEnum;
    'remark'?: string;
}

export const IdentitySourceGetResultProviderEnum = {
    Dingtalk: 'dingtalk',
    Feishu: 'feishu',
} as const;

export type IdentitySourceGetResultProviderEnum = typeof IdentitySourceGetResultProviderEnum[keyof typeof IdentitySourceGetResultProviderEnum];
