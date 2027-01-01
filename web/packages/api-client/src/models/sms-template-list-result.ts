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
 * Get SMS template list
 */
export interface SmsTemplateListResult {
    /**
     * Template type
     */
    'category'?: SmsTemplateListResultCategoryEnum;
    /**
     * Content
     */
    'content'?: string;
    /**
     * Language
     */
    'language'?: SmsTemplateListResultLanguageEnum;
    /**
     * Name
     */
    'name'?: string;
    /**
     * Type
     */
    'type'?: SmsTemplateListResultTypeEnum;
}

export const SmsTemplateListResultCategoryEnum = {
    Code: 'code',
    Notice: 'notice',
} as const;

export type SmsTemplateListResultCategoryEnum = typeof SmsTemplateListResultCategoryEnum[keyof typeof SmsTemplateListResultCategoryEnum];
export const SmsTemplateListResultLanguageEnum = {
    En: 'en',
    Zh: 'zh',
} as const;

export type SmsTemplateListResultLanguageEnum = typeof SmsTemplateListResultLanguageEnum[keyof typeof SmsTemplateListResultLanguageEnum];
export const SmsTemplateListResultTypeEnum = {
    BindPhone: 'bind_phone',
    BindPhoneSuccess: 'bind_phone_success',
    UpdatePhone: 'update_phone',
    ForgetPassword: 'forget_password',
    UpdatePassword: 'update_password',
    ResetPassword: 'reset_password',
    ResetPasswordSuccess: 'reset_password_success',
    Login: 'login',
    Mfa: 'mfa',
    WelcomeSms: 'welcome_sms',
    PasswordSoonExpiredRemind: 'password_soon_expired_remind',
} as const;

export type SmsTemplateListResultTypeEnum = typeof SmsTemplateListResultTypeEnum[keyof typeof SmsTemplateListResultTypeEnum];
