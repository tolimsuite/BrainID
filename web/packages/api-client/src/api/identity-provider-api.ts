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
import type { ApiRestResultIdentityProviderCreateResult } from '../models';
// @ts-ignore
import type { ApiRestResultIdentityProviderResult } from '../models';
// @ts-ignore
import type { ApiRestResultPageIdentityProviderListResult } from '../models';
// @ts-ignore
import type { Filter } from '../models';
// @ts-ignore
import type { IdentityProviderCreateParam } from '../models';
// @ts-ignore
import type { IdpUpdateParam } from '../models';
// @ts-ignore
import type { Sort } from '../models';
/**
 * IdentityProviderApi - axios parameter creator
 */
export const IdentityProviderApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary Create Provider
         * @param {IdentityProviderCreateParam} identityProviderCreateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentityProviderCreateIdentityProvider: async (identityProviderCreateParam: IdentityProviderCreateParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'identityProviderCreateParam' is not null or undefined
            assertParamExists('mgtIdentityProviderCreateIdentityProvider', 'identityProviderCreateParam', identityProviderCreateParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/authn/idp/create`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(identityProviderCreateParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Delete Provider
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentityProviderDeleteIdentityProvider: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtIdentityProviderDeleteIdentityProvider', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/authn/idp/delete/{id}`
                .replace('{id}', encodeURIComponent(String(id)));
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'DELETE', ...baseOptions, ...options};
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
         * @summary Disable Provider
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentityProviderDisableIdentityProvider: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtIdentityProviderDisableIdentityProvider', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/authn/idp/disable/{id}`
                .replace('{id}', encodeURIComponent(String(id)));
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
         * @summary Enable Provider
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentityProviderEnableIdentityProvider: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtIdentityProviderEnableIdentityProvider', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/authn/idp/enable/{id}`
                .replace('{id}', encodeURIComponent(String(id)));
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
         * @summary Get provider details
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentityProviderGetIdentityProvider: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtIdentityProviderGetIdentityProvider', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/authn/idp/get/{id}`
                .replace('{id}', encodeURIComponent(String(id)));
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
         * @summary Provider list
         * @param {string} category Identity provider category
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {string} [name] Identity provider name
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentityProviderGetIdentityProviderList: async (category: string, current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, name?: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'category' is not null or undefined
            assertParamExists('mgtIdentityProviderGetIdentityProviderList', 'category', category)
            const localVarPath = `/apis/brainid.tolim.cn/v1/authn/idp/list`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            if (current !== undefined) {
                localVarQueryParameter['current'] = current;
            }

            if (pageSize !== undefined) {
                localVarQueryParameter['pageSize'] = pageSize;
            }

            if (sorts) {
                localVarQueryParameter['sorts'] = sorts;
            }

            if (filters) {
                localVarQueryParameter['filters'] = filters;
            }

            if (name !== undefined) {
                localVarQueryParameter['name'] = name;
            }

            if (category !== undefined) {
                localVarQueryParameter['category'] = category;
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
         * @summary Update Provider
         * @param {IdpUpdateParam} idpUpdateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentityProviderUpdateIdentityProvider: async (idpUpdateParam: IdpUpdateParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'idpUpdateParam' is not null or undefined
            assertParamExists('mgtIdentityProviderUpdateIdentityProvider', 'idpUpdateParam', idpUpdateParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/authn/idp/update`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'PUT', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            localVarHeaderParameter['Content-Type'] = 'application/json';
            localVarHeaderParameter['Accept'] = 'application/json';

            setSearchParams(localVarUrlObj, localVarQueryParameter);
            let headersFromBaseOptions = baseOptions && baseOptions.headers ? baseOptions.headers : {};
            localVarRequestOptions.headers = {...localVarHeaderParameter, ...headersFromBaseOptions, ...options.headers};
            localVarRequestOptions.data = serializeDataIfNeeded(idpUpdateParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
    }
};

/**
 * IdentityProviderApi - functional programming interface
 */
export const IdentityProviderApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = IdentityProviderApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary Create Provider
         * @param {IdentityProviderCreateParam} identityProviderCreateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtIdentityProviderCreateIdentityProvider(identityProviderCreateParam: IdentityProviderCreateParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultIdentityProviderCreateResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtIdentityProviderCreateIdentityProvider(identityProviderCreateParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['IdentityProviderApi.mgtIdentityProviderCreateIdentityProvider']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Delete Provider
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtIdentityProviderDeleteIdentityProvider(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtIdentityProviderDeleteIdentityProvider(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['IdentityProviderApi.mgtIdentityProviderDeleteIdentityProvider']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Disable Provider
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtIdentityProviderDisableIdentityProvider(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtIdentityProviderDisableIdentityProvider(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['IdentityProviderApi.mgtIdentityProviderDisableIdentityProvider']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Enable Provider
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtIdentityProviderEnableIdentityProvider(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtIdentityProviderEnableIdentityProvider(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['IdentityProviderApi.mgtIdentityProviderEnableIdentityProvider']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get provider details
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtIdentityProviderGetIdentityProvider(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultIdentityProviderResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtIdentityProviderGetIdentityProvider(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['IdentityProviderApi.mgtIdentityProviderGetIdentityProvider']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Provider list
         * @param {string} category Identity provider category
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {string} [name] Identity provider name
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtIdentityProviderGetIdentityProviderList(category: string, current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, name?: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultPageIdentityProviderListResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtIdentityProviderGetIdentityProviderList(category, current, pageSize, sorts, filters, name, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['IdentityProviderApi.mgtIdentityProviderGetIdentityProviderList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Update Provider
         * @param {IdpUpdateParam} idpUpdateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtIdentityProviderUpdateIdentityProvider(idpUpdateParam: IdpUpdateParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtIdentityProviderUpdateIdentityProvider(idpUpdateParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['IdentityProviderApi.mgtIdentityProviderUpdateIdentityProvider']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * IdentityProviderApi - factory interface
 */
export const IdentityProviderApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = IdentityProviderApiFp(configuration)
    return {
        /**
         *
         * @summary Create Provider
         * @param {IdentityProviderApiMgtIdentityProviderCreateIdentityProviderRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentityProviderCreateIdentityProvider(requestParameters: IdentityProviderApiMgtIdentityProviderCreateIdentityProviderRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultIdentityProviderCreateResult> {
            return localVarFp.mgtIdentityProviderCreateIdentityProvider(requestParameters.identityProviderCreateParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Delete Provider
         * @param {IdentityProviderApiMgtIdentityProviderDeleteIdentityProviderRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentityProviderDeleteIdentityProvider(requestParameters: IdentityProviderApiMgtIdentityProviderDeleteIdentityProviderRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtIdentityProviderDeleteIdentityProvider(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Disable Provider
         * @param {IdentityProviderApiMgtIdentityProviderDisableIdentityProviderRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentityProviderDisableIdentityProvider(requestParameters: IdentityProviderApiMgtIdentityProviderDisableIdentityProviderRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtIdentityProviderDisableIdentityProvider(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Enable Provider
         * @param {IdentityProviderApiMgtIdentityProviderEnableIdentityProviderRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentityProviderEnableIdentityProvider(requestParameters: IdentityProviderApiMgtIdentityProviderEnableIdentityProviderRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtIdentityProviderEnableIdentityProvider(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get provider details
         * @param {IdentityProviderApiMgtIdentityProviderGetIdentityProviderRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentityProviderGetIdentityProvider(requestParameters: IdentityProviderApiMgtIdentityProviderGetIdentityProviderRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultIdentityProviderResult> {
            return localVarFp.mgtIdentityProviderGetIdentityProvider(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Provider list
         * @param {IdentityProviderApiMgtIdentityProviderGetIdentityProviderListRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentityProviderGetIdentityProviderList(requestParameters: IdentityProviderApiMgtIdentityProviderGetIdentityProviderListRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultPageIdentityProviderListResult> {
            return localVarFp.mgtIdentityProviderGetIdentityProviderList(requestParameters.category, requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, requestParameters.name, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Update Provider
         * @param {IdentityProviderApiMgtIdentityProviderUpdateIdentityProviderRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentityProviderUpdateIdentityProvider(requestParameters: IdentityProviderApiMgtIdentityProviderUpdateIdentityProviderRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtIdentityProviderUpdateIdentityProvider(requestParameters.idpUpdateParam, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for mgtIdentityProviderCreateIdentityProvider operation in IdentityProviderApi.
 */
export interface IdentityProviderApiMgtIdentityProviderCreateIdentityProviderRequest {
    readonly identityProviderCreateParam: IdentityProviderCreateParam
}

/**
 * Request parameters for mgtIdentityProviderDeleteIdentityProvider operation in IdentityProviderApi.
 */
export interface IdentityProviderApiMgtIdentityProviderDeleteIdentityProviderRequest {
    readonly id: string
}

/**
 * Request parameters for mgtIdentityProviderDisableIdentityProvider operation in IdentityProviderApi.
 */
export interface IdentityProviderApiMgtIdentityProviderDisableIdentityProviderRequest {
    readonly id: string
}

/**
 * Request parameters for mgtIdentityProviderEnableIdentityProvider operation in IdentityProviderApi.
 */
export interface IdentityProviderApiMgtIdentityProviderEnableIdentityProviderRequest {
    readonly id: string
}

/**
 * Request parameters for mgtIdentityProviderGetIdentityProvider operation in IdentityProviderApi.
 */
export interface IdentityProviderApiMgtIdentityProviderGetIdentityProviderRequest {
    readonly id: string
}

/**
 * Request parameters for mgtIdentityProviderGetIdentityProviderList operation in IdentityProviderApi.
 */
export interface IdentityProviderApiMgtIdentityProviderGetIdentityProviderListRequest {
    /**
     * Identity provider category
     */
    readonly category: string

    /**
     * Current page, defaults to the first page
     */
    readonly current?: number

    /**
     * Page size, defaults to ten
     */
    readonly pageSize?: number

    /**
     * Sort
     */
    readonly sorts?: Array<Sort>

    /**
     * Filter
     */
    readonly filters?: Array<Filter>

    /**
     * Identity provider name
     */
    readonly name?: string
}

/**
 * Request parameters for mgtIdentityProviderUpdateIdentityProvider operation in IdentityProviderApi.
 */
export interface IdentityProviderApiMgtIdentityProviderUpdateIdentityProviderRequest {
    readonly idpUpdateParam: IdpUpdateParam
}

/**
 * IdentityProviderApi - object-oriented interface
 */
export class IdentityProviderApi extends BaseAPI {
    /**
     *
     * @summary Create Provider
     * @param {IdentityProviderApiMgtIdentityProviderCreateIdentityProviderRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtIdentityProviderCreateIdentityProvider(requestParameters: IdentityProviderApiMgtIdentityProviderCreateIdentityProviderRequest, options?: RawAxiosRequestConfig) {
        return IdentityProviderApiFp(this.configuration).mgtIdentityProviderCreateIdentityProvider(requestParameters.identityProviderCreateParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Delete Provider
     * @param {IdentityProviderApiMgtIdentityProviderDeleteIdentityProviderRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtIdentityProviderDeleteIdentityProvider(requestParameters: IdentityProviderApiMgtIdentityProviderDeleteIdentityProviderRequest, options?: RawAxiosRequestConfig) {
        return IdentityProviderApiFp(this.configuration).mgtIdentityProviderDeleteIdentityProvider(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Disable Provider
     * @param {IdentityProviderApiMgtIdentityProviderDisableIdentityProviderRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtIdentityProviderDisableIdentityProvider(requestParameters: IdentityProviderApiMgtIdentityProviderDisableIdentityProviderRequest, options?: RawAxiosRequestConfig) {
        return IdentityProviderApiFp(this.configuration).mgtIdentityProviderDisableIdentityProvider(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Enable Provider
     * @param {IdentityProviderApiMgtIdentityProviderEnableIdentityProviderRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtIdentityProviderEnableIdentityProvider(requestParameters: IdentityProviderApiMgtIdentityProviderEnableIdentityProviderRequest, options?: RawAxiosRequestConfig) {
        return IdentityProviderApiFp(this.configuration).mgtIdentityProviderEnableIdentityProvider(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get provider details
     * @param {IdentityProviderApiMgtIdentityProviderGetIdentityProviderRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtIdentityProviderGetIdentityProvider(requestParameters: IdentityProviderApiMgtIdentityProviderGetIdentityProviderRequest, options?: RawAxiosRequestConfig) {
        return IdentityProviderApiFp(this.configuration).mgtIdentityProviderGetIdentityProvider(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Provider list
     * @param {IdentityProviderApiMgtIdentityProviderGetIdentityProviderListRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtIdentityProviderGetIdentityProviderList(requestParameters: IdentityProviderApiMgtIdentityProviderGetIdentityProviderListRequest, options?: RawAxiosRequestConfig) {
        return IdentityProviderApiFp(this.configuration).mgtIdentityProviderGetIdentityProviderList(requestParameters.category, requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, requestParameters.name, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Update Provider
     * @param {IdentityProviderApiMgtIdentityProviderUpdateIdentityProviderRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtIdentityProviderUpdateIdentityProvider(requestParameters: IdentityProviderApiMgtIdentityProviderUpdateIdentityProviderRequest, options?: RawAxiosRequestConfig) {
        return IdentityProviderApiFp(this.configuration).mgtIdentityProviderUpdateIdentityProvider(requestParameters.idpUpdateParam, options).then((request) => request(this.axios, this.basePath));
    }
}
