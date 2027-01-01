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
 * Get organization
 */
export interface OrganizationResult {
    /**
     * Code
     */
    'code'?: string;
    /**
     * Custom fields
     */
    'customFields'?: Record<string, unknown>;
    /**
     * Display path
     */
    'displayPath'?: string;
    /**
     * ID
     */
    'id'?: string;
    /**
     * Name
     */
    'name'?: string;
    /**
     * Order
     */
    'order'?: string;
    /**
     * Remark
     */
    'remark'?: string;
    /**
     * Organization type
     */
    'type'?: OrganizationResultTypeEnum;
}

export const OrganizationResultTypeEnum = {
    Group: 'group',
    Company: 'company',
    Department: 'department',
    Unit: 'unit',
} as const;

export type OrganizationResultTypeEnum = typeof OrganizationResultTypeEnum[keyof typeof OrganizationResultTypeEnum];
