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
 * Update user request
 */
export interface OpenapiUserUpdateParam {
    /**
     * Address
     */
    'address'?: string;
    /**
     * Avatar URL
     */
    'avatar'?: string;
    /**
     * Email
     */
    'email'?: string;
    /**
     * Expiration date
     */
    'expireDate'?: string;
    /**
     * Full name
     */
    'fullName': string;
    /**
     * User ID
     */
    'id': string;
    /**
     * ID card number
     */
    'idCard'?: string;
    /**
     * Nickname
     */
    'nickName'?: string;
    /**
     * Phone number
     */
    'phone'?: string;
    /**
     * Remark
     */
    'remark'?: string;
    /**
     * Status
     */
    'status'?: OpenapiUserUpdateParamStatusEnum;
}

export const OpenapiUserUpdateParamStatusEnum = {
    Enabled: 'enabled',
    Disabled: 'disabled',
    Locked: 'locked',
    ExpiredLocked: 'expired_locked',
    PasswordExpiredLocked: 'password_expired_locked',
} as const;

export type OpenapiUserUpdateParamStatusEnum = typeof OpenapiUserUpdateParamStatusEnum[keyof typeof OpenapiUserUpdateParamStatusEnum];
