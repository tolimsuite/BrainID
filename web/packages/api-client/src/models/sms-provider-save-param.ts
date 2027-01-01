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
import type { TemplateConfig } from './template-config';

/**
 * SMS verification service save request
 */
export interface SmsProviderSaveParam {
    /**
     * Configuration JSON
     */
    'config': { [key: string]: object; };
    /**
     * Send language
     */
    'language': SmsProviderSaveParamLanguageEnum;
    /**
     * Provider
     */
    'provider': SmsProviderSaveParamProviderEnum;
    /**
     * SMS template configuration
     */
    'templates': Array<TemplateConfig>;
}

export const SmsProviderSaveParamLanguageEnum = {
    En: 'en',
    Zh: 'zh',
} as const;

export type SmsProviderSaveParamLanguageEnum = typeof SmsProviderSaveParamLanguageEnum[keyof typeof SmsProviderSaveParamLanguageEnum];
export const SmsProviderSaveParamProviderEnum = {
    Aliyun: 'aliyun',
    Tencent: 'tencent',
    Qiniu: 'qiniu',
} as const;

export type SmsProviderSaveParamProviderEnum = typeof SmsProviderSaveParamProviderEnum[keyof typeof SmsProviderSaveParamProviderEnum];
