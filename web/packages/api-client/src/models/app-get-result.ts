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
 * App response
 */
export interface AppGetResult {
    /**
     * Authorization type
     */
    'authorizationType'?: AppGetResultAuthorizationTypeEnum;
    /**
     * Client ID
     */
    'clientId'?: string;
    /**
     * Client secret
     */
    'clientSecret'?: string;
    /**
     * App code
     */
    'code'?: string;
    /**
     * Created time
     */
    'createTime'?: string;
    /**
     * Enabled
     */
    'enabled'?: boolean;
    'groupIds'?: Array<string>;
    /**
     * App icon
     */
    'icon'?: string;
    /**
     * ID
     */
    'id'?: string;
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
     * Protocol
     */
    'protocol'?: AppGetResultProtocolEnum;
    /**
     * Protocol name
     */
    'protocolName'?: string;
    /**
     * Remark
     */
    'remark'?: string;
    /**
     * Require authentication consent
     */
    'requireAuthConsent'?: boolean;
    /**
     * Template
     */
    'template'?: string;
    /**
     * App type
     */
    'type'?: AppGetResultTypeEnum;
}

export const AppGetResultAuthorizationTypeEnum = {
    Authorization: 'authorization',
    AllAccess: 'all_access',
    Approval: 'approval',
} as const;

export type AppGetResultAuthorizationTypeEnum = typeof AppGetResultAuthorizationTypeEnum[keyof typeof AppGetResultAuthorizationTypeEnum];
export const AppGetResultProtocolEnum = {
    Oidc: 'OIDC',
    Jwt: 'JWT',
    Form: 'FORM',
    Cas: 'CAS',
    Saml: 'SAML',
} as const;

export type AppGetResultProtocolEnum = typeof AppGetResultProtocolEnum[keyof typeof AppGetResultProtocolEnum];
export const AppGetResultTypeEnum = {
    Standard: 'standard',
} as const;

export type AppGetResultTypeEnum = typeof AppGetResultTypeEnum[keyof typeof AppGetResultTypeEnum];
