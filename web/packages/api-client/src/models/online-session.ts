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
import type { GeoLocation } from './geo-location';
// May contain unused imports in some cases
// @ts-ignore
import type { UserAgent } from './user-agent';

/**
 * Response body
 */
export interface OnlineSession {
    'appCode'?: string;
    'appCodes'?: Array<string>;
    'authType'?: string;
    'current'?: boolean;
    'deviceId'?: string;
    /**
     * Unified session device IDs
     */
    'deviceIds'?: Array<string>;
    /**
     * Session expiry time
     */
    'expireTime'?: string;
    'geoLocation'?: GeoLocation;
    'id'?: string;
    'lastRequest'?: string;
    'loginTime'?: string;
    'loginType'?: string;
    'loginTypes'?: Array<string>;
    'sessionId'?: string;
    'sessionIds'?: Array<string>;
    'userAgent'?: UserAgent;
    'userId'?: string;
    'username'?: string;
    'userType'?: string;
}
