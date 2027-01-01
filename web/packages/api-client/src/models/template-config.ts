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
 * SMS template configuration
 */
export interface TemplateConfig {
    'code'?: string;
    'type'?: TemplateConfigTypeEnum;
}

export const TemplateConfigTypeEnum = {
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

export type TemplateConfigTypeEnum = typeof TemplateConfigTypeEnum[keyof typeof TemplateConfigTypeEnum];
