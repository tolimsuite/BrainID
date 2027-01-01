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


import type { Configuration } from '../configuration';
import type { AxiosPromise, AxiosInstance, RawAxiosRequestConfig } from 'axios';
import globalAxios from 'axios';
// Some imports not used depending on template conditions
// @ts-ignore
import { DUMMY_BASE_URL, assertParamExists, setApiKeyToObject, setBasicAuthToObject, setBearerAuthToObject, setOAuthToObject, setSearchParams, serializeDataIfNeeded, toPathString, createRequestFunction, replaceWithSerializableTypeIfNeeded } from '../common';
// @ts-ignore
import { BASE_PATH, COLLECTION_FORMATS, type RequestArgs, BaseAPI, RequiredError, operationServerMap } from '../base';
// @ts-ignore
import type { ApiRestResultBoolean } from '../models';
// @ts-ignore
import type { ApiRestResultGeoIpProviderResult } from '../models';
// @ts-ignore
import type { ApiRestResultGeoLocation } from '../models';
// @ts-ignore
import type { GeoIpProviderSaveParam } from '../models';
/**
 * GeoIpDatabaseApi - axios parameter creator
 */
export const GeoIpDatabaseApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary Disable geolocation service
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtGeoIpLibraryDisableGeoIpLibrary: async (options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/geo_ip/disable`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'PUT', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            localVarHeaderParameter['Accept'] = 'application/json';

            setSearchParams(localVarUrlObj, localVarQueryParameter);
            let headersFromBaseOptions = baseOptions && baseOptions.headers ? baseOptions.headers : {};
            localVarRequestOptions.headers = {...localVarHeaderParameter, ...headersFromBaseOptions, ...options.headers};

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Get geolocation configuration
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtGeoIpLibraryGetGeoIpLibrary: async (options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/geo_ip/config`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            localVarHeaderParameter['Accept'] = 'application/json';

            setSearchParams(localVarUrlObj, localVarQueryParameter);
            let headersFromBaseOptions = baseOptions && baseOptions.headers ? baseOptions.headers : {};
            localVarRequestOptions.headers = {...localVarHeaderParameter, ...headersFromBaseOptions, ...options.headers};

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Query IP geolocation
         * @param {string} ip IP
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtGeoIpLibraryGetGeoLocation: async (ip: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'ip' is not null or undefined
            assertParamExists('mgtGeoIpLibraryGetGeoLocation', 'ip', ip)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/geo_ip/get_location`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            if (ip !== undefined) {
                localVarQueryParameter['ip'] = ip;
            }

            localVarHeaderParameter['Accept'] = 'application/json';

            setSearchParams(localVarUrlObj, localVarQueryParameter);
            let headersFromBaseOptions = baseOptions && baseOptions.headers ? baseOptions.headers : {};
            localVarRequestOptions.headers = {...localVarHeaderParameter, ...headersFromBaseOptions, ...options.headers};

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Save geolocation configuration
         * @param {GeoIpProviderSaveParam} geoIpProviderSaveParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtGeoIpLibrarySaveGeoIpLibrary: async (geoIpProviderSaveParam: GeoIpProviderSaveParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'geoIpProviderSaveParam' is not null or undefined
            assertParamExists('mgtGeoIpLibrarySaveGeoIpLibrary', 'geoIpProviderSaveParam', geoIpProviderSaveParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/geo_ip/save`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'POST', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            localVarHeaderParameter['Content-Type'] = 'application/json';
            localVarHeaderParameter['Accept'] = 'application/json';

            setSearchParams(localVarUrlObj, localVarQueryParameter);
            let headersFromBaseOptions = baseOptions && baseOptions.headers ? baseOptions.headers : {};
            localVarRequestOptions.headers = {...localVarHeaderParameter, ...headersFromBaseOptions, ...options.headers};
            localVarRequestOptions.data = serializeDataIfNeeded(geoIpProviderSaveParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
    }
};

/**
 * GeoIpDatabaseApi - functional programming interface
 */
export const GeoIpDatabaseApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = GeoIpDatabaseApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary Disable geolocation service
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtGeoIpLibraryDisableGeoIpLibrary(options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtGeoIpLibraryDisableGeoIpLibrary(options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['GeoIpDatabaseApi.mgtGeoIpLibraryDisableGeoIpLibrary']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get geolocation configuration
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtGeoIpLibraryGetGeoIpLibrary(options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultGeoIpProviderResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtGeoIpLibraryGetGeoIpLibrary(options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['GeoIpDatabaseApi.mgtGeoIpLibraryGetGeoIpLibrary']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Query IP geolocation
         * @param {string} ip IP
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtGeoIpLibraryGetGeoLocation(ip: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultGeoLocation>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtGeoIpLibraryGetGeoLocation(ip, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['GeoIpDatabaseApi.mgtGeoIpLibraryGetGeoLocation']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Save geolocation configuration
         * @param {GeoIpProviderSaveParam} geoIpProviderSaveParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtGeoIpLibrarySaveGeoIpLibrary(geoIpProviderSaveParam: GeoIpProviderSaveParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtGeoIpLibrarySaveGeoIpLibrary(geoIpProviderSaveParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['GeoIpDatabaseApi.mgtGeoIpLibrarySaveGeoIpLibrary']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * GeoIpDatabaseApi - factory interface
 */
export const GeoIpDatabaseApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = GeoIpDatabaseApiFp(configuration)
    return {
        /**
         *
         * @summary Disable geolocation service
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtGeoIpLibraryDisableGeoIpLibrary(options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtGeoIpLibraryDisableGeoIpLibrary(options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get geolocation configuration
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtGeoIpLibraryGetGeoIpLibrary(options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultGeoIpProviderResult> {
            return localVarFp.mgtGeoIpLibraryGetGeoIpLibrary(options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Query IP geolocation
         * @param {GeoIpDatabaseApiMgtGeoIpLibraryGetGeoLocationRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtGeoIpLibraryGetGeoLocation(requestParameters: GeoIpDatabaseApiMgtGeoIpLibraryGetGeoLocationRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultGeoLocation> {
            return localVarFp.mgtGeoIpLibraryGetGeoLocation(requestParameters.ip, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Save geolocation configuration
         * @param {GeoIpDatabaseApiMgtGeoIpLibrarySaveGeoIpLibraryRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtGeoIpLibrarySaveGeoIpLibrary(requestParameters: GeoIpDatabaseApiMgtGeoIpLibrarySaveGeoIpLibraryRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtGeoIpLibrarySaveGeoIpLibrary(requestParameters.geoIpProviderSaveParam, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for mgtGeoIpLibraryGetGeoLocation operation in GeoIpDatabaseApi.
 */
export interface GeoIpDatabaseApiMgtGeoIpLibraryGetGeoLocationRequest {
    /**
     * IP
     */
    readonly ip: string
}

/**
 * Request parameters for mgtGeoIpLibrarySaveGeoIpLibrary operation in GeoIpDatabaseApi.
 */
export interface GeoIpDatabaseApiMgtGeoIpLibrarySaveGeoIpLibraryRequest {
    readonly geoIpProviderSaveParam: GeoIpProviderSaveParam
}

/**
 * GeoIpDatabaseApi - object-oriented interface
 */
export class GeoIpDatabaseApi extends BaseAPI {
    /**
     *
     * @summary Disable geolocation service
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtGeoIpLibraryDisableGeoIpLibrary(options?: RawAxiosRequestConfig) {
        return GeoIpDatabaseApiFp(this.configuration).mgtGeoIpLibraryDisableGeoIpLibrary(options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get geolocation configuration
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtGeoIpLibraryGetGeoIpLibrary(options?: RawAxiosRequestConfig) {
        return GeoIpDatabaseApiFp(this.configuration).mgtGeoIpLibraryGetGeoIpLibrary(options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Query IP geolocation
     * @param {GeoIpDatabaseApiMgtGeoIpLibraryGetGeoLocationRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtGeoIpLibraryGetGeoLocation(requestParameters: GeoIpDatabaseApiMgtGeoIpLibraryGetGeoLocationRequest, options?: RawAxiosRequestConfig) {
        return GeoIpDatabaseApiFp(this.configuration).mgtGeoIpLibraryGetGeoLocation(requestParameters.ip, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Save geolocation configuration
     * @param {GeoIpDatabaseApiMgtGeoIpLibrarySaveGeoIpLibraryRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtGeoIpLibrarySaveGeoIpLibrary(requestParameters: GeoIpDatabaseApiMgtGeoIpLibrarySaveGeoIpLibraryRequest, options?: RawAxiosRequestConfig) {
        return GeoIpDatabaseApiFp(this.configuration).mgtGeoIpLibrarySaveGeoIpLibrary(requestParameters.geoIpProviderSaveParam, options).then((request) => request(this.axios, this.basePath));
    }
}
