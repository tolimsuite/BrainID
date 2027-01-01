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
 * Mail provider save request
 */
export interface MailProviderSaveParam {
    /**
     * Send language
     */
    'language': MailProviderSaveParamLanguageEnum;
    /**
     * Port
     */
    'port'?: number;
    /**
     * Provider
     */
    'provider': MailProviderSaveParamProviderEnum;
    /**
     * Security validation
     */
    'safetyType'?: MailProviderSaveParamSafetyTypeEnum;
    /**
     * Password
     */
    'secret'?: string;
    /**
     * SMTP address
     */
    'smtpUrl'?: string;
    /**
     * Username
     */
    'username'?: string;
}

export const MailProviderSaveParamLanguageEnum = {
    En: 'en',
    Zh: 'zh',
} as const;

export type MailProviderSaveParamLanguageEnum = typeof MailProviderSaveParamLanguageEnum[keyof typeof MailProviderSaveParamLanguageEnum];
export const MailProviderSaveParamProviderEnum = {
    Customize: 'customize',
    Tencent: 'tencent',
    Aliyun: 'aliyun',
    Netease: 'netease',
} as const;

export type MailProviderSaveParamProviderEnum = typeof MailProviderSaveParamProviderEnum[keyof typeof MailProviderSaveParamProviderEnum];
export const MailProviderSaveParamSafetyTypeEnum = {
    None: 'none',
    Ssl: 'ssl',
} as const;

export type MailProviderSaveParamSafetyTypeEnum = typeof MailProviderSaveParamSafetyTypeEnum[keyof typeof MailProviderSaveParamSafetyTypeEnum];
