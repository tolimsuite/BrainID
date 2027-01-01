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
import type { PasswordPolicySubjectResult } from './password-policy-subject-result';


/**
 * Password policy
 */
export interface PasswordPolicyResult {
    /**
     * Created time
     */
    'createTime'?: string;
    /**
     * Custom weak passwords
     */
    'customWeakPassword'?: string;
    /**
     * Password history check
     */
    'historyPasswordCheck'?: boolean;
    /**
     * Password history check count
     */
    'historyPasswordCheckCount'?: number;
    /**
     * Illegal sequence check
     */
    'illegalSequenceCheck'?: boolean;
    /**
     * Account information check
     */
    'includeAccountCheck'?: boolean;
    /**
     * Repeated character limit
     */
    'notSameChars'?: number;
    /**
     * Maximum password length
     */
    'passwordBiggestLength'?: number;
    /**
     * Password complexity
     */
    'passwordComplexity'?: PasswordPolicyResultPasswordComplexityEnum;
    /**
     * Minimum password length
     */
    'passwordLeastLength'?: number;
    /**
     * Password validity days
     */
    'passwordValidDays'?: number;
    /**
     * Password expiration warning days
     */
    'passwordValidWarnBeforeDays'?: number;
    /**
     * Weak password check
     */
    'weakPasswordCheck'?: boolean;
    /**
     * Policy description
     */
    'description'?: string;
    /**
     * Enabled
     */
    'enabled'?: boolean;
    /**
     * Excluded user IDs
     */
    'excludedUserIds'?: Array<string>;
    /**
     * Policy ID
     */
    'id'?: string;
    /**
     * Policy name
     */
    'name'?: string;
    /**
     * Evaluation priority, lower values are evaluated first
     */
    'priority'?: number;
    /**
     * Included user, user group or organization conditions
     */
    'subjects'?: Array<PasswordPolicySubjectResult>;
    /**
     * Updated time
     */
    'updateTime'?: string;
    /**
     * User scope
     */
    'userScope'?: PasswordPolicyResultUserScopeEnum;
}

export const PasswordPolicyResultPasswordComplexityEnum = {
    _0: '0',
    _1: '1',
    _2: '2',
    _3: '3',
    _4: '4',
    _5: '5',
} as const;

export type PasswordPolicyResultPasswordComplexityEnum = typeof PasswordPolicyResultPasswordComplexityEnum[keyof typeof PasswordPolicyResultPasswordComplexityEnum];
export const PasswordPolicyResultUserScopeEnum = {
    AllUsers: 'ALL_USERS',
    Custom: 'CUSTOM',
} as const;

export type PasswordPolicyResultUserScopeEnum = typeof PasswordPolicyResultUserScopeEnum[keyof typeof PasswordPolicyResultUserScopeEnum];
