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
 * Password policy subject condition
 */
export interface PasswordPolicySubjectResult {
    /**
     * Subject ID
     */
    'subjectId'?: string;
    /**
     * Subject type
     */
    'subjectType'?: PasswordPolicySubjectResultSubjectTypeEnum;
}

export const PasswordPolicySubjectResultSubjectTypeEnum = {
    User: 'USER',
    UserGroup: 'USER_GROUP',
    Organization: 'ORGANIZATION',
    Position: 'POSITION',
} as const;

export type PasswordPolicySubjectResultSubjectTypeEnum = typeof PasswordPolicySubjectResultSubjectTypeEnum[keyof typeof PasswordPolicySubjectResultSubjectTypeEnum];
