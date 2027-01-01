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
 * App access policy response
 */
export interface AppAccessPolicyResult {
    /**
     * App icon
     */
    'appIcon'?: string;
    /**
     * App ID
     */
    'appId'?: string;
    /**
     * App name
     */
    'appName'?: string;
    /**
     * App protocol
     */
    'appProtocol'?: string;
    /**
     * App template
     */
    'appTemplate'?: string;
    /**
     * App type
     */
    'appType'?: string;
    /**
     * Added time
     */
    'createTime'?: string;
    /**
     * Enabled
     */
    'enabled'?: boolean;
    /**
     * id
     */
    'id'?: string;
    /**
     * Subject ID
     */
    'subjectId'?: string;
    /**
     * Subject
     */
    'subjectName'?: string;
    /**
     * Subject type
     */
    'subjectType'?: AppAccessPolicyResultSubjectTypeEnum;
}

export const AppAccessPolicyResultSubjectTypeEnum = {
    Role: 'ROLE',
    User: 'USER',
    Organization: 'ORGANIZATION',
    UserGroup: 'USER_GROUP',
    Client: 'CLIENT',
    Position: 'POSITION',
} as const;

export type AppAccessPolicyResultSubjectTypeEnum = typeof AppAccessPolicyResultSubjectTypeEnum[keyof typeof AppAccessPolicyResultSubjectTypeEnum];
