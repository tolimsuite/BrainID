/* tslint:disable */
/* eslint-disable */
/**
 * BrainID
 * BrainID identity and authorization API
 *
 * The version of the OpenAPI document: 0.1.10-ga
 *
 *
 * This file is part of the checked-in BrainID API client.
 * Do not edit the class manually.
 */



/**
 * Reset password with the current password
 */
export interface ResetPasswordRequest {
    'newPassword': string;
    'oldPassword': string;
}
