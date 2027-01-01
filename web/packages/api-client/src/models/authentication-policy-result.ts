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
import type { AuthenticationPolicySubjectResult } from './authentication-policy-subject-result';

/**
 * Authentication policy
 */
export interface AuthenticationPolicyResult {
    /**
     * Created time
     */
    'createTime'?: string;
    /**
     * Policy description
     */
    'description'?: string;
    /**
     * Policy effect
     */
    'effect'?: AuthenticationPolicyResultEffectEnum;
    /**
     * Enabled
     */
    'enabled'?: boolean;
    /**
     * End of the valid time range
     */
    'endTime'?: string;
    /**
     * Excluded user IDs
     */
    'excludedUserIds'?: Array<string>;
    /**
     * Policy ID
     */
    'id'?: string;
    /**
     * MFA methods
     */
    'mfaMethods'?: Array<AuthenticationPolicyResultMfaMethodsEnum>;
    /**
     * Policy name
     */
    'name'?: string;
    /**
     * Evaluation priority, lower values are evaluated first
     */
    'priority'?: number;
    /**
     * Region codes
     */
    'regionCodes'?: Array<string>;
    /**
     * Region scope
     */
    'regionScope'?: AuthenticationPolicyResultRegionScopeEnum;
    /**
     * Whether MFA is required
     */
    'requireMfa'?: boolean;
    /**
     * Start of the valid time range
     */
    'startTime'?: string;
    /**
     * Included user, user group or organization conditions
     */
    'subjects'?: Array<AuthenticationPolicySubjectResult>;
    /**
     * Time scope
     */
    'timeScope'?: AuthenticationPolicyResultTimeScopeEnum;
    /**
     * Updated time
     */
    'updateTime'?: string;
    /**
     * User scope
     */
    'userScope'?: AuthenticationPolicyResultUserScopeEnum;
}

export const AuthenticationPolicyResultEffectEnum = {
    Allow: 'ALLOW',
    Deny: 'DENY',
} as const;

export type AuthenticationPolicyResultEffectEnum = typeof AuthenticationPolicyResultEffectEnum[keyof typeof AuthenticationPolicyResultEffectEnum];
export const AuthenticationPolicyResultRegionScopeEnum = {
    Unlimited: 'UNLIMITED',
    Inside: 'INSIDE',
    Outside: 'OUTSIDE',
} as const;

export type AuthenticationPolicyResultRegionScopeEnum = typeof AuthenticationPolicyResultRegionScopeEnum[keyof typeof AuthenticationPolicyResultRegionScopeEnum];
export const AuthenticationPolicyResultTimeScopeEnum = {
    Unlimited: 'UNLIMITED',
    Custom: 'CUSTOM',
} as const;

export type AuthenticationPolicyResultTimeScopeEnum = typeof AuthenticationPolicyResultTimeScopeEnum[keyof typeof AuthenticationPolicyResultTimeScopeEnum];
export const AuthenticationPolicyResultUserScopeEnum = {
    AllUsers: 'ALL_USERS',
    Custom: 'CUSTOM',
} as const;

export type AuthenticationPolicyResultUserScopeEnum = typeof AuthenticationPolicyResultUserScopeEnum[keyof typeof AuthenticationPolicyResultUserScopeEnum];
export const AuthenticationPolicyResultMfaMethodsEnum = {
    Sms: 'SMS',
    Email: 'EMAIL',
    Otp: 'OTP',
    Face: 'FACE',
    Fingerprint: 'FINGERPRINT',
} as const;

export type AuthenticationPolicyResultMfaMethodsEnum = typeof AuthenticationPolicyResultMfaMethodsEnum[keyof typeof AuthenticationPolicyResultMfaMethodsEnum];
