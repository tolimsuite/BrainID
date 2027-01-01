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
import type { PageIdentitySourceEventRecordListResult } from './page-identity-source-event-record-list-result';

/**
 * API REST
 */
export interface ApiRestResultPageIdentitySourceEventRecordListResult {
    /**
     * Message
     */
    'message'?: string;
    /**
     * Request ID
     */
    'requestId'?: string;
    'result'?: PageIdentitySourceEventRecordListResult;
    /**
     * Status
     */
    'status'?: string;
    /**
     * Whether successful
     */
    'success'?: boolean;
}
