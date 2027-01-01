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
 * Identity source save request
 */
export interface IdentitySourceCreateParam {
    'name': string;
    'provider': IdentitySourceCreateParamProviderEnum;
    'remark'?: string;
}

export const IdentitySourceCreateParamProviderEnum = {
    Dingtalk: 'dingtalk',
    Feishu: 'feishu',
} as const;

export type IdentitySourceCreateParamProviderEnum = typeof IdentitySourceCreateParamProviderEnum[keyof typeof IdentitySourceCreateParamProviderEnum];
