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
 * User detail response
 */
export interface OpenapiUserResult {
    /**
     * Address
     */
    'address'?: string;
    /**
     * Authentication count
     */
    'authTotal'?: string;
    /**
     * Avatar URL
     */
    'avatar'?: string;
    /**
     * Created at
     */
    'createTime'?: string;
    /**
     * Data origin
     */
    'dataOrigin'?: string;
    /**
     * Email
     */
    'email'?: string;
    /**
     * Email verification valid
     */
    'emailVerified'?: boolean;
    /**
     * Expiration time
     */
    'expireDate'?: string;
    /**
     * External ID
     */
    'externalId'?: string;
    /**
     * Full name
     */
    'fullName'?: string;
    /**
     * ID
     */
    'id'?: string;
    /**
     * ID card number
     */
    'idCard'?: string;
    /**
     * Last login IP
     */
    'lastAuthIp'?: string;
    /**
     * Last authentication time
     */
    'lastAuthTime'?: string;
    /**
     * Nickname
     */
    'nickName'?: string;
    /**
     * Phone number
     */
    'phone'?: string;
    /**
     * Phone verification valid
     */
    'phoneVerified'?: boolean;
    /**
     * Remark
     */
    'remark'?: string;
    /**
     * Status
     */
    'status'?: string;
    /**
     * Updated at
     */
    'updateTime'?: string;
    /**
     * Username
     */
    'username'?: string;
}
