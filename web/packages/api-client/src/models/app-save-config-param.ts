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
 * App configuration update request
 */
export interface AppSaveConfigParam {
    /**
     * Configuration
     */
    'config': { [key: string]: object; };
    /**
     * App ID
     */
    'id': string;
    /**
     * Template
     */
    'template': string;
}
