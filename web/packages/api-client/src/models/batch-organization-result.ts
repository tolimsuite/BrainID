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
 * Batch get organization response
 */
export interface BatchOrganizationResult {
    /**
     * Code
     */
    'code'?: string;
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
    'type'?: BatchOrganizationResultTypeEnum;
}

export const BatchOrganizationResultTypeEnum = {
    Group: 'group',
    Company: 'company',
    Department: 'department',
    Unit: 'unit',
} as const;

export type BatchOrganizationResultTypeEnum = typeof BatchOrganizationResultTypeEnum[keyof typeof BatchOrganizationResultTypeEnum];
