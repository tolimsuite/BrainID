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
import type { EmailProviderConfigResult } from './email-provider-config-result';

/**
 * API REST
 */
export interface ApiRestResultEmailProviderConfigResult {
    /**
     * Message
     */
    'message'?: string;
    /**
     * Request ID
     */
    'requestId'?: string;
    'result'?: EmailProviderConfigResult;
    /**
     * Status
     */
    'status'?: string;
    /**
     * Whether successful
     */
    'success'?: boolean;
}
