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
 * Identity source configuration validator request
 */
export interface IdentitySourceConfigValidatorParam {
    /**
     * Configuration
     */
    'config': { [key: string]: object; };
    /**
     * Identity source provider
     */
    'provider': IdentitySourceConfigValidatorParamProviderEnum;
}

export const IdentitySourceConfigValidatorParamProviderEnum = {
    Dingtalk: 'dingtalk',
    Feishu: 'feishu',
} as const;

export type IdentitySourceConfigValidatorParamProviderEnum = typeof IdentitySourceConfigValidatorParamProviderEnum[keyof typeof IdentitySourceConfigValidatorParamProviderEnum];
