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
import type { PasswordInitializeConfig } from './password-initialize-config';

/**
 * Create User request
 */
export interface UserCreateParam {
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
     * Nickname
     */
    'nickName'?: string;
    /**
     * Organization
     */
    'organizationId': string;
    /**
     * Login password
     */
    'password': string;
    'passwordInitializeConfig'?: PasswordInitializeConfig;
    /**
     * Phone number
     */
    'phone'?: string;
    /**
     * Remark
     */
    'remark'?: string;
    /**
     * Username
     */
    'username': string;
}
