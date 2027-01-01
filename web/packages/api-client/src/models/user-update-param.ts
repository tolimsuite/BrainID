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
 * Update User request
 */
export interface UserUpdateParam {
    /**
     * Address
     */
    'address'?: string;
    /**
     * Avatar URL
     */
    'avatar'?: string;
    /**
     * Custom fields
     */
    'customFields'?: Record<string, unknown>;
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
    'status'?: UserUpdateParamStatusEnum;
}

export const UserUpdateParamStatusEnum = {
    Enabled: 'enabled',
    Disabled: 'disabled',
    Locked: 'locked',
    ExpiredLocked: 'expired_locked',
    PasswordExpiredLocked: 'password_expired_locked',
} as const;

export type UserUpdateParamStatusEnum = typeof UserUpdateParamStatusEnum[keyof typeof UserUpdateParamStatusEnum];
