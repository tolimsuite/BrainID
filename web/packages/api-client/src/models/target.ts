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
 * Target
 */
export interface Target {
    'id'?: string;
    'name'?: string;
    'type'?: TargetTypeEnum;
    'typeName'?: string;
}

export const TargetTypeEnum = {
    User: 'user',
    UserDetail: 'user_detail',
    UserGroup: 'user_group',
    UserGroupMember: 'user_group_member',
    IdentitySource: 'identity_source',
    Organization: 'organization',
    Application: 'application',
    ApplicationAccount: 'application_account',
    Session: 'session',
    AppPermissionResource: 'app_permission_resource',
    AppPermissionPolicy: 'app_permission_policy',
    AppPermissionRole: 'app_permission_role',
    AppGroup: 'app_group',
    Role: 'role',
    Administrator: 'administrator',
    PasswordPolicy: 'password_policy',
    AuthenticationPolicy: 'authentication_policy',
    MailTemplate: 'mail_template',
    IdentityProvider: 'identity_provider',
    Mgt: 'mgt',
    Uc: 'uc',
    UserIdp: 'user_idp',
} as const;

export type TargetTypeEnum = typeof TargetTypeEnum[keyof typeof TargetTypeEnum];
