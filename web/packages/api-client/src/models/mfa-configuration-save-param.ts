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
 * MFA configuration save parameters
 */
export interface MfaConfigurationSaveParam {
    /**
     * Enabled MFA methods
     */
    'enabledMethods': Array<MfaConfigurationSaveParamEnabledMethodsEnum>;
}

export const MfaConfigurationSaveParamEnabledMethodsEnum = {
    Sms: 'SMS',
    Email: 'EMAIL',
    Otp: 'OTP',
    Face: 'FACE',
    Fingerprint: 'FINGERPRINT',
} as const;

export type MfaConfigurationSaveParamEnabledMethodsEnum = typeof MfaConfigurationSaveParamEnabledMethodsEnum[keyof typeof MfaConfigurationSaveParamEnabledMethodsEnum];
