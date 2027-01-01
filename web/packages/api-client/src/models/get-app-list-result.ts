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
 * Get app list
 */
export interface GetAppListResult {
    /**
     * Access status
     */
    'accessStatus'?: GetAppListResultAccessStatusEnum;
    /**
     * Authorization type
     */
    'authorizationType'?: GetAppListResultAuthorizationTypeEnum;
    'code'?: string;
    'description'?: string;
    'icon'?: string;
    'id'?: string;
    'initLoginUrl'?: string;
    /**
     * Successful application login count
     */
    'loginCount'?: number;
    'name'?: string;
    'protocol'?: GetAppListResultProtocolEnum;
    /**
     * Access request ID
     */
    'requestId'?: string;
    /**
     * Access request reason
     */
    'requestReason'?: string;
    /**
     * Reviewed time
     */
    'reviewedTime'?: string;
    /**
     * Review remark
     */
    'reviewRemark'?: string;
    'template'?: string;
    'type'?: GetAppListResultTypeEnum;
}

export const GetAppListResultAccessStatusEnum = {
    Authorized: 'authorized',
    Pending: 'pending',
    Rejected: 'rejected',
    Apply: 'apply',
} as const;

export type GetAppListResultAccessStatusEnum = typeof GetAppListResultAccessStatusEnum[keyof typeof GetAppListResultAccessStatusEnum];
export const GetAppListResultAuthorizationTypeEnum = {
    Authorization: 'authorization',
    AllAccess: 'all_access',
    Approval: 'approval',
} as const;

export type GetAppListResultAuthorizationTypeEnum = typeof GetAppListResultAuthorizationTypeEnum[keyof typeof GetAppListResultAuthorizationTypeEnum];
export const GetAppListResultProtocolEnum = {
    Oidc: 'OIDC',
    Jwt: 'JWT',
    Form: 'FORM',
    Cas: 'CAS',
    Saml: 'SAML',
} as const;

export type GetAppListResultProtocolEnum = typeof GetAppListResultProtocolEnum[keyof typeof GetAppListResultProtocolEnum];
export const GetAppListResultTypeEnum = {
    Standard: 'standard',
} as const;

export type GetAppListResultTypeEnum = typeof GetAppListResultTypeEnum[keyof typeof GetAppListResultTypeEnum];
