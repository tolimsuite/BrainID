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
import type { Target } from './target';
// May contain unused imports in some cases
// @ts-ignore
import type { UserAgent } from './user-agent';

/**
 * Audit log list response
 */
export interface AuditListResult {
    /**
     * Event status
     */
    'eventStatus'?: AuditListResultEventStatusEnum;
    /**
     * Event time
     */
    'eventTime'?: string;
    /**
     * Event type
     */
    'eventType'?: string;
    'geoLocation'?: GeoLocation;
    /**
     * ID
     */
    'id'?: string;
    /**
     * Target
     */
    'targets'?: Array<Target>;
    'userAgent'?: UserAgent;
    /**
     * UserID
     */
    'userId'?: string;
    /**
     * UserType
     */
    'userType'?: string;
    /**
     * Username
     */
    'username'?: string;
}

export const AuditListResultEventStatusEnum = {
    Success: 'success',
    Fail: 'fail',
} as const;

export type AuditListResultEventStatusEnum = typeof AuditListResultEventStatusEnum[keyof typeof AuditListResultEventStatusEnum];
