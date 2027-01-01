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
 * Authentication policy subject condition
 */
export interface AuthenticationPolicySubjectResult {
    /**
     * Subject ID
     */
    'subjectId'?: string;
    /**
     * Subject type
     */
    'subjectType'?: AuthenticationPolicySubjectResultSubjectTypeEnum;
}

export const AuthenticationPolicySubjectResultSubjectTypeEnum = {
    User: 'USER',
    UserGroup: 'USER_GROUP',
    Organization: 'ORGANIZATION',
    Position: 'POSITION',
} as const;

export type AuthenticationPolicySubjectResultSubjectTypeEnum = typeof AuthenticationPolicySubjectResultSubjectTypeEnum[keyof typeof AuthenticationPolicySubjectResultSubjectTypeEnum];
