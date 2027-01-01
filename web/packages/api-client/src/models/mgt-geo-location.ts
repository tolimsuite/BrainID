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
import type { GeoLocationProvider } from './geo-location-provider';

/**
 * Response body
 */
export interface MgtGeoLocation {
    'cityCode'?: string;
    'cityName'?: string;
    'continentCode'?: string;
    'continentName'?: string;
    'countryCode'?: string;
    'countryName'?: string;
    'ip'?: string;
    'latitude'?: number;
    'longitude'?: number;
    'provider'?: GeoLocationProvider;
    'provinceCode'?: string;
    'provinceName'?: string;
}
