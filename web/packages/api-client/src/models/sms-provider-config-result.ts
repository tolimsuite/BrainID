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
import type { SmsProviderConfig } from './sms-provider-config';
// May contain unused imports in some cases
// @ts-ignore
import type { TemplateConfig } from './template-config';

/**
 * SMS provider configuration response
 */
export interface SmsProviderConfigResult {
    'hasSecret'?: boolean;
    'config'?: SmsProviderConfig;
    'desc'?: string;
    'enabled'?: boolean;
    'language'?: string;
    'provider'?: SmsProviderConfigResultProviderEnum;
    'templates'?: Array<TemplateConfig>;
}

export const SmsProviderConfigResultProviderEnum = {
    Aliyun: 'aliyun',
    Tencent: 'tencent',
    Qiniu: 'qiniu',
} as const;

export type SmsProviderConfigResultProviderEnum = typeof SmsProviderConfigResultProviderEnum[keyof typeof SmsProviderConfigResultProviderEnum];
