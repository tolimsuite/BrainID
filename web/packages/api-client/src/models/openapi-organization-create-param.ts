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
 * Create organization request
 */
export interface OpenapiOrganizationCreateParam {
    /**
     * Region
     */
    'area'?: string;
    /**
     * Code
     */
    'code'?: string;
    /**
     * Organization description
     */
    'desc'?: string;
    /**
     * Enabled
     */
    'enabled'?: boolean;
    /**
     * External ID
     */
    'externalId'?: string;
    /**
     * Organization name
     */
    'name': string;
    /**
     * Organization order
     */
    'order'?: string;
    /**
     * Parent organization
     */
    'parentId': string;
    /**
     * Organization type
     */
    'type': OpenapiOrganizationCreateParamTypeEnum;
}

export const OpenapiOrganizationCreateParamTypeEnum = {
    Group: 'group',
    Company: 'company',
    Department: 'department',
    Unit: 'unit',
} as const;

export type OpenapiOrganizationCreateParamTypeEnum = typeof OpenapiOrganizationCreateParamTypeEnum[keyof typeof OpenapiOrganizationCreateParamTypeEnum];
