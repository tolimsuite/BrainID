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
 * App list response
 */
export interface AppListResult {
    'enabled'?: boolean;
    'icon'?: string;
    'id'?: string;
    'name'?: string;
    'protocol'?: AppListResultProtocolEnum;
    'remark'?: string;
    'template'?: string;
    'type'?: AppListResultTypeEnum;
}

export const AppListResultProtocolEnum = {
    Oidc: 'OIDC',
    Jwt: 'JWT',
    Form: 'FORM',
    Cas: 'CAS',
    Saml: 'SAML',
} as const;

export type AppListResultProtocolEnum = typeof AppListResultProtocolEnum[keyof typeof AppListResultProtocolEnum];
export const AppListResultTypeEnum = {
    Standard: 'standard',
} as const;

export type AppListResultTypeEnum = typeof AppListResultTypeEnum[keyof typeof AppListResultTypeEnum];
