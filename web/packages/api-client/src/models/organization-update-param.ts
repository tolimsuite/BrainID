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
 * Update Organization request
 */
export interface OrganizationUpdateParam {
    /**
     * Custom fields
     */
    'customFields'?: Record<string, unknown>;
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
    'type': OrganizationUpdateParamTypeEnum;
}

export const OrganizationUpdateParamTypeEnum = {
    Group: 'group',
    Company: 'company',
    Department: 'department',
    Unit: 'unit',
} as const;

export type OrganizationUpdateParamTypeEnum = typeof OrganizationUpdateParamTypeEnum[keyof typeof OrganizationUpdateParamTypeEnum];
