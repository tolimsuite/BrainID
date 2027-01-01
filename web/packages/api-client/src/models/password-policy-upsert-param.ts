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
import type { PasswordPolicySubjectParam } from './password-policy-subject-param';


/**
 * Password policy upsert parameters
 */
export interface PasswordPolicyUpsertParam {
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
    'passwordComplexity'?: PasswordPolicyUpsertParamPasswordComplexityEnum;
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
     * Excluded user IDs
     */
    'excludedUserIds'?: Array<string>;
    /**
     * Policy name
     */
    'name': string;
    /**
     * Evaluation priority, lower values are evaluated first (defaults to 100)
     */
    'priority'?: number;
    /**
     * Included user, user group or organization conditions
     */
    'subjects'?: Array<PasswordPolicySubjectParam>;
    /**
     * User scope
     */
    'userScope': PasswordPolicyUpsertParamUserScopeEnum;
}

export const PasswordPolicyUpsertParamPasswordComplexityEnum = {
    _0: '0',
    _1: '1',
    _2: '2',
    _3: '3',
    _4: '4',
    _5: '5',
} as const;

export type PasswordPolicyUpsertParamPasswordComplexityEnum = typeof PasswordPolicyUpsertParamPasswordComplexityEnum[keyof typeof PasswordPolicyUpsertParamPasswordComplexityEnum];
export const PasswordPolicyUpsertParamUserScopeEnum = {
    AllUsers: 'ALL_USERS',
    Custom: 'CUSTOM',
} as const;

export type PasswordPolicyUpsertParamUserScopeEnum = typeof PasswordPolicyUpsertParamUserScopeEnum[keyof typeof PasswordPolicyUpsertParamUserScopeEnum];
