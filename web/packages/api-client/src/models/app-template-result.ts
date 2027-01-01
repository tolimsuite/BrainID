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
 * App template
 */
export interface AppTemplateResult {
    'code'?: string;
    'desc'?: string;
    'icon'?: string;
    'name'?: string;
    'protocol'?: AppTemplateResultProtocolEnum;
    'type'?: AppTemplateResultTypeEnum;
}

export const AppTemplateResultProtocolEnum = {
    Oidc: 'OIDC',
    Jwt: 'JWT',
    Form: 'FORM',
    Cas: 'CAS',
    Saml: 'SAML',
} as const;

export type AppTemplateResultProtocolEnum = typeof AppTemplateResultProtocolEnum[keyof typeof AppTemplateResultProtocolEnum];
export const AppTemplateResultTypeEnum = {
    Standard: 'standard',
} as const;

export type AppTemplateResultTypeEnum = typeof AppTemplateResultTypeEnum[keyof typeof AppTemplateResultTypeEnum];
