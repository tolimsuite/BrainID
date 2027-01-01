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
 * Password policy save parameters
 */
export interface PasswordPolicySaveParam {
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
    'passwordComplexity'?: PasswordPolicySaveParamPasswordComplexityEnum;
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
}

export const PasswordPolicySaveParamPasswordComplexityEnum = {
    _0: '0',
    _1: '1',
    _2: '2',
    _3: '3',
    _4: '4',
    _5: '5',
} as const;

export type PasswordPolicySaveParamPasswordComplexityEnum = typeof PasswordPolicySaveParamPasswordComplexityEnum[keyof typeof PasswordPolicySaveParamPasswordComplexityEnum];
