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
 * Current session status response
 */
export interface CurrentStatusResult {
    /**
     * Whether the session is authenticated
     */
    'authenticated'?: boolean;
    /**
     * Session status
     */
    'status'?: CurrentStatusResultStatusEnum;
}

export const CurrentStatusResultStatusEnum = {
    RequireBindIdp: 'require_bind_idp',
    RequireResetPassword: 'require_reset_password',
} as const;

export type CurrentStatusResultStatusEnum = typeof CurrentStatusResultStatusEnum[keyof typeof CurrentStatusResultStatusEnum];
