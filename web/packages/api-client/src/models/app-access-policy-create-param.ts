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
 * App access policy create parameters
 */
export interface AppAccessPolicyCreateParam {
    /**
     * App ID
     */
    'appId': string;
    /**
     * Subject
     */
    'subjectIds': Array<string>;
    /**
     * Subject type
     */
    'subjectType': AppAccessPolicyCreateParamSubjectTypeEnum;
}

export const AppAccessPolicyCreateParamSubjectTypeEnum = {
    Role: 'ROLE',
    User: 'USER',
    Organization: 'ORGANIZATION',
    UserGroup: 'USER_GROUP',
    Client: 'CLIENT',
    Position: 'POSITION',
} as const;

export type AppAccessPolicyCreateParamSubjectTypeEnum = typeof AppAccessPolicyCreateParamSubjectTypeEnum[keyof typeof AppAccessPolicyCreateParamSubjectTypeEnum];
