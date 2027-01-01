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
 * App certificate list response
 */
export interface AppCertListResult {
    'appId'?: string;
    'cert'?: string;
    'id'?: string;
    'keyLong'?: number;
    'signAlgo'?: string;
    'usingType'?: AppCertListResultUsingTypeEnum;
}

export const AppCertListResultUsingTypeEnum = {
    OidcJwk: 'oidc_jwk',
    JwtEncrypt: 'jwt_encrypt',
    SamlSigning: 'saml_signing',
} as const;

export type AppCertListResultUsingTypeEnum = typeof AppCertListResultUsingTypeEnum[keyof typeof AppCertListResultUsingTypeEnum];
