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
 * Create Organization request
 */
export interface OrganizationCreateParam {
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
    'type': OrganizationCreateParamTypeEnum;
}

export const OrganizationCreateParamTypeEnum = {
    Group: 'group',
    Company: 'company',
    Department: 'department',
    Unit: 'unit',
} as const;

export type OrganizationCreateParamTypeEnum = typeof OrganizationCreateParamTypeEnum[keyof typeof OrganizationCreateParamTypeEnum];
