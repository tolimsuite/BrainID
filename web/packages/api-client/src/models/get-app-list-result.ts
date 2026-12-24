/* tslint:disable */
/* eslint-disable */
/**
 * BrainID
 * BrainID identity and authorization API
 *
 * The version of the OpenAPI document: 0.1.10-ga
 *
 *
 * This file is part of the checked-in BrainID API client.
 * Do not edit the class manually.
 */



/**
 * Get app list
 */
export interface GetAppListResult {
    'code'?: string;
    'description'?: string;
    'icon'?: string;
    'id'?: string;
    'initLoginUrl'?: string;
    'name'?: string;
    'protocol'?: GetAppListResultProtocolEnum;
    'template'?: string;
    'type'?: GetAppListResultTypeEnum;
}

export const GetAppListResultProtocolEnum = {
    Oidc: 'OIDC',
    Jwt: 'JWT',
    Form: 'FORM',
    Cas: 'CAS',
    Saml: 'SAML',
} as const;

export type GetAppListResultProtocolEnum = typeof GetAppListResultProtocolEnum[keyof typeof GetAppListResultProtocolEnum];
export const GetAppListResultTypeEnum = {
    Standard: 'standard',
} as const;

export type GetAppListResultTypeEnum = typeof GetAppListResultTypeEnum[keyof typeof GetAppListResultTypeEnum];
