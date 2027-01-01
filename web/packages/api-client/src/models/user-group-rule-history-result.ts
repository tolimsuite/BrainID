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
 * User group rule history result
 */
export interface UserGroupRuleHistoryResult {
    /**
     * Creator
     */
    'createBy'?: string;
    /**
     * Create time
     */
    'createTime'?: string;
    /**
     * Filter rule
     */
    'filterRule'?: Record<string, unknown> | null;
    /**
     * Group ID
     */
    'groupId'?: string;
    /**
     * ID
     */
    'id'?: string;
    /**
     * Version
     */
    'version'?: number;
}
