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
 * Update organization request
 */
export interface OpenapiOrganizationUpdateParam {
    /**
     * Organization description
     */
    'desc'?: string;
    /**
     * Enabled
     */
    'enabled'?: boolean;
    /**
     * Organization ID
     */
    'id': string;
    /**
     * Organization name
     */
    'name': string;
    /**
     * Organization order
     */
    'order'?: string;
    /**
     * Organization type
     */
    'type': OpenapiOrganizationUpdateParamTypeEnum;
}

export const OpenapiOrganizationUpdateParamTypeEnum = {
    Group: 'group',
    Company: 'company',
    Department: 'department',
    Unit: 'unit',
} as const;

export type OpenapiOrganizationUpdateParamTypeEnum = typeof OpenapiOrganizationUpdateParamTypeEnum[keyof typeof OpenapiOrganizationUpdateParamTypeEnum];
