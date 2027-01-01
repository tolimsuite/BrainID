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
import type { AuthenticationPolicySubjectParam } from './authentication-policy-subject-param';

/**
 * Authentication policy save parameters
 */
export interface AuthenticationPolicySaveParam {
    /**
     * Policy description
     */
    'description'?: string;
    /**
     * Policy effect
     */
    'effect': AuthenticationPolicySaveParamEffectEnum;
    /**
     * End of the valid time range
     */
    'endTime'?: string;
    /**
     * Excluded user IDs
     */
    'excludedUserIds'?: Array<string>;
    /**
     * MFA methods
     */
    'mfaMethods'?: Array<AuthenticationPolicySaveParamMfaMethodsEnum>;
    /**
     * Policy name
     */
    'name': string;
    /**
     * Evaluation priority, lower values are evaluated first
     */
    'priority': number;
    /**
     * Region codes
     */
    'regionCodes'?: Array<string>;
    /**
     * Region scope
     */
    'regionScope': AuthenticationPolicySaveParamRegionScopeEnum;
    /**
     * Whether MFA is required
     */
    'requireMfa': boolean;
    /**
     * Start of the valid time range
     */
    'startTime'?: string;
    /**
     * Included users, user groups or organizations
     */
    'subjects'?: Array<AuthenticationPolicySubjectParam>;
    /**
     * Time scope
     */
    'timeScope': AuthenticationPolicySaveParamTimeScopeEnum;
    /**
     * User scope
     */
    'userScope': AuthenticationPolicySaveParamUserScopeEnum;
}

export const AuthenticationPolicySaveParamEffectEnum = {
    Allow: 'ALLOW',
    Deny: 'DENY',
} as const;

export type AuthenticationPolicySaveParamEffectEnum = typeof AuthenticationPolicySaveParamEffectEnum[keyof typeof AuthenticationPolicySaveParamEffectEnum];
export const AuthenticationPolicySaveParamRegionScopeEnum = {
    Unlimited: 'UNLIMITED',
    Inside: 'INSIDE',
    Outside: 'OUTSIDE',
} as const;

export type AuthenticationPolicySaveParamRegionScopeEnum = typeof AuthenticationPolicySaveParamRegionScopeEnum[keyof typeof AuthenticationPolicySaveParamRegionScopeEnum];
export const AuthenticationPolicySaveParamTimeScopeEnum = {
    Unlimited: 'UNLIMITED',
    Custom: 'CUSTOM',
} as const;

export type AuthenticationPolicySaveParamTimeScopeEnum = typeof AuthenticationPolicySaveParamTimeScopeEnum[keyof typeof AuthenticationPolicySaveParamTimeScopeEnum];
export const AuthenticationPolicySaveParamUserScopeEnum = {
    AllUsers: 'ALL_USERS',
    Custom: 'CUSTOM',
} as const;

export type AuthenticationPolicySaveParamUserScopeEnum = typeof AuthenticationPolicySaveParamUserScopeEnum[keyof typeof AuthenticationPolicySaveParamUserScopeEnum];
export const AuthenticationPolicySaveParamMfaMethodsEnum = {
    Sms: 'SMS',
    Email: 'EMAIL',
    Otp: 'OTP',
    Face: 'FACE',
    Fingerprint: 'FINGERPRINT',
} as const;

export type AuthenticationPolicySaveParamMfaMethodsEnum = typeof AuthenticationPolicySaveParamMfaMethodsEnum[keyof typeof AuthenticationPolicySaveParamMfaMethodsEnum];
