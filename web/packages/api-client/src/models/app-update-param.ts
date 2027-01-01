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
 * App update request
 */
export interface AppUpdateParam {
    /**
     * Authorization type
     */
    'authorizationType'?: AppUpdateParamAuthorizationTypeEnum;
    /**
     * App group ID
     */
    'groupIds'?: Array<string>;
    /**
     * App icon
     */
    'icon'?: string;
    /**
     * App ID
     */
    'id': string;
    /**
     * Logout notification URL (HTTPS, localhost HTTP allowed)
     */
    'logoutNotificationUrl'?: string;
    /**
     * App name
     */
    'name'?: string;
    /**
     * Open API allowed organization IDs
     */
    'openApiOrganizationIds'?: Array<string>;
    /**
     * Open API scopes
     */
    'openApiScopes'?: Array<string>;
    /**
     * Remark
     */
    'remark'?: string;
    /**
     * Require authentication consent
     */
    'requireAuthConsent'?: boolean;
}

export const AppUpdateParamAuthorizationTypeEnum = {
    Authorization: 'authorization',
    AllAccess: 'all_access',
    Approval: 'approval',
} as const;

export type AppUpdateParamAuthorizationTypeEnum = typeof AppUpdateParamAuthorizationTypeEnum[keyof typeof AppUpdateParamAuthorizationTypeEnum];
