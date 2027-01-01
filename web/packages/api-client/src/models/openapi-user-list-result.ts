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
 * Paginated user response
 */
export interface OpenapiUserListResult {
    /**
     * Authentication count
     */
    'authTotal'?: number;
    /**
     * Avatar URL
     */
    'avatar'?: string;
    /**
     * Data origin
     */
    'dataOrigin'?: string;
    /**
     * Email
     */
    'email'?: string;
    /**
     * Email verified
     */
    'emailVerified'?: boolean;
    /**
     * Full name
     */
    'fullName'?: string;
    /**
     * User ID
     */
    'id'?: string;
    /**
     * Last authentication time
     */
    'lastAuthTime'?: string;
    /**
     * Last password change time
     */
    'lastUpdatePasswordTime'?: string;
    /**
     * Organization directory
     */
    'orgDisplayPath'?: string;
    /**
     * Phone number
     */
    'phone'?: string;
    /**
     * Phone verified
     */
    'phoneVerified'?: boolean;
    /**
     * Status
     */
    'status'?: string;
    /**
     * Username
     */
    'username'?: string;
}
