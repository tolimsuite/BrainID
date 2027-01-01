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
 * Login record
 */
export interface LoginRecordResult {
    'id'?: string;
    'eventType'?: LoginRecordResultEventTypeEnum;
    'appId'?: string;
    'appName'?: string;
    'appCode'?: string;
    'appIcon'?: string;
    'method'?: string;
    'status'?: LoginRecordResultStatusEnum;
    'userAgent'?: UserAgent;
    'geoLocation'?: GeoLocation;
    'eventTime'?: string;
}

export const LoginRecordResultEventTypeEnum = {
    LoginUc: 'login_uc',
    LoginMgt: 'login_mgt',
    AppSso: 'app_sso',
} as const;

export type LoginRecordResultEventTypeEnum = typeof LoginRecordResultEventTypeEnum[keyof typeof LoginRecordResultEventTypeEnum];
export const LoginRecordResultStatusEnum = {
    Success: 'success',
    Fail: 'fail',
} as const;

export type LoginRecordResultStatusEnum = typeof LoginRecordResultStatusEnum[keyof typeof LoginRecordResultStatusEnum];
