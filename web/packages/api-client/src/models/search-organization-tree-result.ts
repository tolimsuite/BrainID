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
 * Organization tree response
 */
export interface SearchOrganizationTreeResult {
    /**
     * Child items
     */
    'children'?: Array<SearchOrganizationTreeResult>;
    /**
     * Code
     */
    'code'?: string;
    /**
     * Data origin
     */
    'dataOrigin'?: string;
    /**
     * Display path
     */
    'displayPath'?: string;
    /**
     * Enabled
     */
    'enabled'?: boolean;
    /**
     * External ID
     */
    'externalId'?: string;
    /**
     * ID
     */
    'id'?: string;
    /**
     * Leaf node
     */
    'isLeaf'?: boolean;
    /**
     * Name
     */
    'name'?: string;
    /**
     * Order
     */
    'order'?: number;
    /**
     * Parent
     */
    'parentId'?: string;
    /**
     * Type
     */
    'type'?: string;
}
