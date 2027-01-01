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
 * Mail provider configuration response
 */
export interface EmailProviderConfigResult {
    'hasSecret'?: boolean;
    'config'?: string;
    'desc'?: string;
    'enabled'?: boolean;
    'language'?: EmailProviderConfigResultLanguageEnum;
    'port'?: number;
    'provider'?: EmailProviderConfigResultProviderEnum;
    'safetyType'?: EmailProviderConfigResultSafetyTypeEnum;
    'secret'?: string;
    'smtpUrl'?: string;
    'username'?: string;
}

export const EmailProviderConfigResultLanguageEnum = {
    En: 'en',
    Zh: 'zh',
} as const;

export type EmailProviderConfigResultLanguageEnum = typeof EmailProviderConfigResultLanguageEnum[keyof typeof EmailProviderConfigResultLanguageEnum];
export const EmailProviderConfigResultProviderEnum = {
    Customize: 'customize',
    Tencent: 'tencent',
    Aliyun: 'aliyun',
    Netease: 'netease',
} as const;

export type EmailProviderConfigResultProviderEnum = typeof EmailProviderConfigResultProviderEnum[keyof typeof EmailProviderConfigResultProviderEnum];
export const EmailProviderConfigResultSafetyTypeEnum = {
    None: 'none',
    Ssl: 'ssl',
} as const;

export type EmailProviderConfigResultSafetyTypeEnum = typeof EmailProviderConfigResultSafetyTypeEnum[keyof typeof EmailProviderConfigResultSafetyTypeEnum];
