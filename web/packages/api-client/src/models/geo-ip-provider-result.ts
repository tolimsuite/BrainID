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
 * Get geolocation provider configuration
 */
export interface GeoIpProviderResult {
    /**
     * Configuration
     */
    'hasSecret'?: boolean;
    'config'?: object;
    /**
     * Enabled
     */
    'enabled'?: boolean;
    /**
     * Geolocation provider
     */
    'provider': string;
}
