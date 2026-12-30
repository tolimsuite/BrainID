/* tslint:disable */
/* eslint-disable */
/**
 * BrainID
 * BrainID identity and authorization API
 *
 * The version of the OpenAPI document: 0.1.13-ga
 *
 *
 * This file is part of the checked-in BrainID API client.
 * Do not edit the class manually.
 */


// May contain unused imports in some cases
// @ts-ignore
import type { GeoLocation } from './geo-location';
// May contain unused imports in some cases
// @ts-ignore
import type { UserAgent } from './user-agent';

/**
 * Response body
 */
export interface OnlineSession {
    'appCode'?: string;
    'authType'?: string;
    'deviceId'?: string;
    'geoLocation'?: GeoLocation;
    'id'?: string;
    'lastRequest'?: string;
    'loginTime'?: string;
    'loginType'?: string;
    'sessionId'?: string;
    'userAgent'?: UserAgent;
    'userId'?: string;
    'username'?: string;
    'userType'?: string;
}
