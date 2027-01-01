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
import type { WeakPasswordLibListResult } from './weak-password-lib-list-result';

/**
 * API REST
 */
export interface ApiRestResultListWeakPasswordLibListResult {
    /**
     * Message
     */
    'message'?: string;
    /**
     * Request ID
     */
    'requestId'?: string;
    /**
     * Response body
     */
    'result'?: Array<WeakPasswordLibListResult>;
    /**
     * Status
     */
    'status'?: string;
    /**
     * Whether successful
     */
    'success'?: boolean;
}
