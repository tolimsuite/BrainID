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
 * Position response
 */
export interface PositionResult {
    /**
     * Position ID
     */
    'id'?: string;
    /**
     * Position name
     */
    'name'?: string;
    /**
     * Position code
     */
    'code'?: string;
    /**
     * Sort order
     */
    'sort'?: number;
    /**
     * Enabled
     */
    'enabled'?: boolean;
    /**
     * Remark
     */
    'remark'?: string;
    /**
     * Member count
     */
    'memberCount'?: number;
    /**
     * Created time
     */
    'createTime'?: string;
    /**
     * Updated time
     */
    'updateTime'?: string;
}
