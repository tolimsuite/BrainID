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
 * App access request response
 */
export interface AppAccessRequestResult {
    /**
     * Request ID
     */
    'id'?: string;
    /**
     * App ID
     */
    'appId'?: string;
    /**
     * App name
     */
    'appName'?: string;
    /**
     * App icon
     */
    'appIcon'?: string;
    /**
     * App template
     */
    'appTemplate'?: string;
    /**
     * App protocol
     */
    'appProtocol'?: AppAccessRequestResultAppProtocolEnum;
    /**
     * App type
     */
    'appType'?: AppAccessRequestResultAppTypeEnum;
    /**
     * App code
     */
    'appCode'?: string;
    /**
     * User ID
     */
    'userId'?: string;
    /**
     * Username
     */
    'username'?: string;
    /**
     * Full name
     */
    'fullName'?: string;
    /**
     * Avatar
     */
    'avatar'?: string;
    /**
     * Request reason
     */
    'reason'?: string;
    /**
     * Status
     */
    'status'?: AppAccessRequestResultStatusEnum;
    /**
     * Review remark
     */
    'reviewRemark'?: string;
    /**
     * Reviewer ID
     */
    'reviewerId'?: string;
    /**
     * Reviewer name
     */
    'reviewerName'?: string;
    /**
     * Reviewed time
     */
    'reviewedTime'?: string;
    /**
     * Created time
     */
    'createTime'?: string;
    /**
     * Updated time
     */
    'updateTime'?: string;
}

export const AppAccessRequestResultAppProtocolEnum = {
    Oidc: 'OIDC',
    Jwt: 'JWT',
    Form: 'FORM',
    Cas: 'CAS',
    Saml: 'SAML',
} as const;

export type AppAccessRequestResultAppProtocolEnum = typeof AppAccessRequestResultAppProtocolEnum[keyof typeof AppAccessRequestResultAppProtocolEnum];
export const AppAccessRequestResultAppTypeEnum = {
    Standard: 'standard',
} as const;

export type AppAccessRequestResultAppTypeEnum = typeof AppAccessRequestResultAppTypeEnum[keyof typeof AppAccessRequestResultAppTypeEnum];
export const AppAccessRequestResultStatusEnum = {
    Pending: 'PENDING',
    Approved: 'APPROVED',
    Rejected: 'REJECTED',
    Cancelled: 'CANCELLED',
} as const;

export type AppAccessRequestResultStatusEnum = typeof AppAccessRequestResultStatusEnum[keyof typeof AppAccessRequestResultStatusEnum];
