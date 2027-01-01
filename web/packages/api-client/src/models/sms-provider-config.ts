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



export interface SmsProviderConfig {
    'provider': SmsProviderConfigProviderEnum;
}

export const SmsProviderConfigProviderEnum = {
    Aliyun: 'aliyun',
    Tencent: 'tencent',
    Qiniu: 'qiniu',
} as const;

export type SmsProviderConfigProviderEnum = typeof SmsProviderConfigProviderEnum[keyof typeof SmsProviderConfigProviderEnum];
