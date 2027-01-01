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
 * MFA configuration
 */
export interface MfaConfigurationResult {
    /**
     * Enabled MFA methods
     */
    'enabledMethods'?: Array<MfaConfigurationResultEnabledMethodsEnum>;
    /**
     * Supported MFA methods
     */
    'supportedMethods'?: Array<MfaConfigurationResultSupportedMethodsEnum>;
}

export const MfaConfigurationResultEnabledMethodsEnum = {
    Sms: 'SMS',
    Email: 'EMAIL',
    Otp: 'OTP',
    Face: 'FACE',
    Fingerprint: 'FINGERPRINT',
} as const;

export type MfaConfigurationResultEnabledMethodsEnum = typeof MfaConfigurationResultEnabledMethodsEnum[keyof typeof MfaConfigurationResultEnabledMethodsEnum];
export const MfaConfigurationResultSupportedMethodsEnum = {
    Sms: 'SMS',
    Email: 'EMAIL',
    Otp: 'OTP',
    Face: 'FACE',
    Fingerprint: 'FINGERPRINT',
} as const;

export type MfaConfigurationResultSupportedMethodsEnum = typeof MfaConfigurationResultSupportedMethodsEnum[keyof typeof MfaConfigurationResultSupportedMethodsEnum];
