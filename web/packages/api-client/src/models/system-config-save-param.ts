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
 * System configuration save parameters
 */
export interface SystemConfigSaveParam {
    /**
     * System name (1-50 characters)
     */
    'name': string;
    /**
     * System icon (PNG, JPG or ICO, <= 2MB)
     */
    'icon'?: File;
    /**
     * Reset the icon to the default
     */
    'removeIcon'?: boolean;
}
