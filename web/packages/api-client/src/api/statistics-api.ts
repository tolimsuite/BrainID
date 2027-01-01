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
import type { AnalysisQuery } from '../models';
// @ts-ignore
import type { ApiRestResultListAppVisitRankResult } from '../models';
// @ts-ignore
import type { ApiRestResultListAuthnHotProviderResult } from '../models';
// @ts-ignore
import type { ApiRestResultListAuthnQuantityResult } from '../models';
// @ts-ignore
import type { ApiRestResultListAuthnZoneResult } from '../models';
// @ts-ignore
import type { ApiRestResultOverviewResult } from '../models';
/**
 * StatisticsApi - axios parameter creator
 */
export const StatisticsApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary App access ranking
         * @param {AnalysisQuery} query
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAnalysisAppVisitRank: async (query: AnalysisQuery, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'query' is not null or undefined
            assertParamExists('mgtAnalysisAppVisitRank', 'query', query)
            const localVarPath = `/apis/brainid.tolim.cn/v1/analysis/app/visit_rank`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            if (query !== undefined) {
                if (typeof query === 'object' && query !== null && !Array.isArray(query)) {
                    for (const [key, value] of Object.entries(query)) {
                        localVarQueryParameter[key] = value;
                    }
                } else {
                    localVarQueryParameter['query'] = query;
                }
            }

            localVarHeaderParameter['Accept'] = '*/*';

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
         * @summary Top identity providers
         * @param {AnalysisQuery} query
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAnalysisAuthnHotProvider: async (query: AnalysisQuery, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'query' is not null or undefined
            assertParamExists('mgtAnalysisAuthnHotProvider', 'query', query)
            const localVarPath = `/apis/brainid.tolim.cn/v1/analysis/authn/hot_provider`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            if (query !== undefined) {
                if (typeof query === 'object' && query !== null && !Array.isArray(query)) {
                    for (const [key, value] of Object.entries(query)) {
                        localVarQueryParameter[key] = value;
                    }
                } else {
                    localVarQueryParameter['query'] = query;
                }
            }

            localVarHeaderParameter['Accept'] = '*/*';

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
         * @summary Authentication count
         * @param {AnalysisQuery} query
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAnalysisAuthnQuantity: async (query: AnalysisQuery, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'query' is not null or undefined
            assertParamExists('mgtAnalysisAuthnQuantity', 'query', query)
            const localVarPath = `/apis/brainid.tolim.cn/v1/analysis/authn/quantity`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            if (query !== undefined) {
                if (typeof query === 'object' && query !== null && !Array.isArray(query)) {
                    for (const [key, value] of Object.entries(query)) {
                        localVarQueryParameter[key] = value;
                    }
                } else {
                    localVarQueryParameter['query'] = query;
                }
            }

            localVarHeaderParameter['Accept'] = '*/*';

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
         * @summary Login region
         * @param {AnalysisQuery} query
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAnalysisAuthnZone: async (query: AnalysisQuery, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'query' is not null or undefined
            assertParamExists('mgtAnalysisAuthnZone', 'query', query)
            const localVarPath = `/apis/brainid.tolim.cn/v1/analysis/authn/zone`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            if (query !== undefined) {
                if (typeof query === 'object' && query !== null && !Array.isArray(query)) {
                    for (const [key, value] of Object.entries(query)) {
                        localVarQueryParameter[key] = value;
                    }
                } else {
                    localVarQueryParameter['query'] = query;
                }
            }

            localVarHeaderParameter['Accept'] = '*/*';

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
         * @summary Overview
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAnalysisOverview: async (options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/analysis/overview`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            localVarHeaderParameter['Accept'] = '*/*';

            setSearchParams(localVarUrlObj, localVarQueryParameter);
            let headersFromBaseOptions = baseOptions && baseOptions.headers ? baseOptions.headers : {};
            localVarRequestOptions.headers = {...localVarHeaderParameter, ...headersFromBaseOptions, ...options.headers};

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
    }
};

/**
 * StatisticsApi - functional programming interface
 */
export const StatisticsApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = StatisticsApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary App access ranking
         * @param {AnalysisQuery} query
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAnalysisAppVisitRank(query: AnalysisQuery, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultListAppVisitRankResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAnalysisAppVisitRank(query, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['StatisticsApi.mgtAnalysisAppVisitRank']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Top identity providers
         * @param {AnalysisQuery} query
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAnalysisAuthnHotProvider(query: AnalysisQuery, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultListAuthnHotProviderResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAnalysisAuthnHotProvider(query, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['StatisticsApi.mgtAnalysisAuthnHotProvider']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Authentication count
         * @param {AnalysisQuery} query
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAnalysisAuthnQuantity(query: AnalysisQuery, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultListAuthnQuantityResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAnalysisAuthnQuantity(query, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['StatisticsApi.mgtAnalysisAuthnQuantity']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Login region
         * @param {AnalysisQuery} query
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAnalysisAuthnZone(query: AnalysisQuery, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultListAuthnZoneResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAnalysisAuthnZone(query, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['StatisticsApi.mgtAnalysisAuthnZone']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Overview
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAnalysisOverview(options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultOverviewResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAnalysisOverview(options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['StatisticsApi.mgtAnalysisOverview']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * StatisticsApi - factory interface
 */
export const StatisticsApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = StatisticsApiFp(configuration)
    return {
        /**
         *
         * @summary App access ranking
         * @param {StatisticsApiMgtAnalysisAppVisitRankRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAnalysisAppVisitRank(requestParameters: StatisticsApiMgtAnalysisAppVisitRankRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultListAppVisitRankResult> {
            return localVarFp.mgtAnalysisAppVisitRank(requestParameters.query, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Top identity providers
         * @param {StatisticsApiMgtAnalysisAuthnHotProviderRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAnalysisAuthnHotProvider(requestParameters: StatisticsApiMgtAnalysisAuthnHotProviderRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultListAuthnHotProviderResult> {
            return localVarFp.mgtAnalysisAuthnHotProvider(requestParameters.query, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Authentication count
         * @param {StatisticsApiMgtAnalysisAuthnQuantityRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAnalysisAuthnQuantity(requestParameters: StatisticsApiMgtAnalysisAuthnQuantityRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultListAuthnQuantityResult> {
            return localVarFp.mgtAnalysisAuthnQuantity(requestParameters.query, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Login region
         * @param {StatisticsApiMgtAnalysisAuthnZoneRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAnalysisAuthnZone(requestParameters: StatisticsApiMgtAnalysisAuthnZoneRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultListAuthnZoneResult> {
            return localVarFp.mgtAnalysisAuthnZone(requestParameters.query, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Overview
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAnalysisOverview(options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultOverviewResult> {
            return localVarFp.mgtAnalysisOverview(options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for mgtAnalysisAppVisitRank operation in StatisticsApi.
 */
export interface StatisticsApiMgtAnalysisAppVisitRankRequest {
    readonly query: AnalysisQuery
}

/**
 * Request parameters for mgtAnalysisAuthnHotProvider operation in StatisticsApi.
 */
export interface StatisticsApiMgtAnalysisAuthnHotProviderRequest {
    readonly query: AnalysisQuery
}

/**
 * Request parameters for mgtAnalysisAuthnQuantity operation in StatisticsApi.
 */
export interface StatisticsApiMgtAnalysisAuthnQuantityRequest {
    readonly query: AnalysisQuery
}

/**
 * Request parameters for mgtAnalysisAuthnZone operation in StatisticsApi.
 */
export interface StatisticsApiMgtAnalysisAuthnZoneRequest {
    readonly query: AnalysisQuery
}

/**
 * StatisticsApi - object-oriented interface
 */
export class StatisticsApi extends BaseAPI {
    /**
     *
     * @summary App access ranking
     * @param {StatisticsApiMgtAnalysisAppVisitRankRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAnalysisAppVisitRank(requestParameters: StatisticsApiMgtAnalysisAppVisitRankRequest, options?: RawAxiosRequestConfig) {
        return StatisticsApiFp(this.configuration).mgtAnalysisAppVisitRank(requestParameters.query, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Top identity providers
     * @param {StatisticsApiMgtAnalysisAuthnHotProviderRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAnalysisAuthnHotProvider(requestParameters: StatisticsApiMgtAnalysisAuthnHotProviderRequest, options?: RawAxiosRequestConfig) {
        return StatisticsApiFp(this.configuration).mgtAnalysisAuthnHotProvider(requestParameters.query, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Authentication count
     * @param {StatisticsApiMgtAnalysisAuthnQuantityRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAnalysisAuthnQuantity(requestParameters: StatisticsApiMgtAnalysisAuthnQuantityRequest, options?: RawAxiosRequestConfig) {
        return StatisticsApiFp(this.configuration).mgtAnalysisAuthnQuantity(requestParameters.query, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Login region
     * @param {StatisticsApiMgtAnalysisAuthnZoneRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAnalysisAuthnZone(requestParameters: StatisticsApiMgtAnalysisAuthnZoneRequest, options?: RawAxiosRequestConfig) {
        return StatisticsApiFp(this.configuration).mgtAnalysisAuthnZone(requestParameters.query, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Overview
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAnalysisOverview(options?: RawAxiosRequestConfig) {
        return StatisticsApiFp(this.configuration).mgtAnalysisOverview(options).then((request) => request(this.axios, this.basePath));
    }
}
