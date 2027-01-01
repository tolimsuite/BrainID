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


// May contain unused imports in some cases
// @ts-ignore
import type { OpenapiAppAccountListResult } from './openapi-app-account-list-result';
// May contain unused imports in some cases
// @ts-ignore
import type { Pagination } from './pagination';

/**
 * Response result
 */
export interface OpenapiPageAppAccountListResult {
    /**
     * Data items
     */
    'list'?: Array<OpenapiAppAccountListResult>;
    'pagination'?: Pagination;
}
