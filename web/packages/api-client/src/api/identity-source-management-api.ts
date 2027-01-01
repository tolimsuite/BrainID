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
import type { ApiRestResultIdentitySourceConfigGetResult } from '../models';
// @ts-ignore
import type { ApiRestResultIdentitySourceCreateResult } from '../models';
// @ts-ignore
import type { ApiRestResultIdentitySourceGetResult } from '../models';
// @ts-ignore
import type { ApiRestResultPageIdentitySourceListResult } from '../models';
// @ts-ignore
import type { Filter } from '../models';
// @ts-ignore
import type { IdentitySourceConfigSaveParam } from '../models';
// @ts-ignore
import type { IdentitySourceConfigValidatorParam } from '../models';
// @ts-ignore
import type { IdentitySourceCreateParam } from '../models';
// @ts-ignore
import type { IdentitySourceUpdateParam } from '../models';
// @ts-ignore
import type { Sort } from '../models';
/**
 * IdentitySourceManagementApi - axios parameter creator
 */
export const IdentitySourceManagementApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary Create identity source
         * @param {IdentitySourceCreateParam} identitySourceCreateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentitySourceCreateIdentitySource: async (identitySourceCreateParam: IdentitySourceCreateParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'identitySourceCreateParam' is not null or undefined
            assertParamExists('mgtIdentitySourceCreateIdentitySource', 'identitySourceCreateParam', identitySourceCreateParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/identity_source/create`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(identitySourceCreateParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Delete identity source
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentitySourceDeleteIdentitySource: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtIdentitySourceDeleteIdentitySource', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/identity_source/delete/{id}`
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
         * @summary Disable identity source
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentitySourceDisableIdentitySource: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtIdentitySourceDisableIdentitySource', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/identity_source/disable/{id}`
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
         * @summary Enable identity source
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentitySourceEnableIdentitySource: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtIdentitySourceEnableIdentitySource', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/identity_source/enable/{id}`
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
         * @summary Get identity provider
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentitySourceGetIdentitySource: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtIdentitySourceGetIdentitySource', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/identity_source/get/{id}`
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
         * @summary Get identity source configuration
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentitySourceGetIdentitySourceConfig: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtIdentitySourceGetIdentitySourceConfig', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/identity_source/get/config/{id}`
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
         * @summary Identity source list
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {string} [name] Identity source name
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentitySourceGetIdentitySourceList: async (current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, name?: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/identity_source/list`;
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
         * @summary Identity source configuration validation
         * @param {IdentitySourceConfigValidatorParam} identitySourceConfigValidatorParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentitySourceIdentitySourceConfigValidator: async (identitySourceConfigValidatorParam: IdentitySourceConfigValidatorParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'identitySourceConfigValidatorParam' is not null or undefined
            assertParamExists('mgtIdentitySourceIdentitySourceConfigValidator', 'identitySourceConfigValidatorParam', identitySourceConfigValidatorParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/identity_source/config_validator`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(identitySourceConfigValidatorParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Save Identity source configuration
         * @param {IdentitySourceConfigSaveParam} identitySourceConfigSaveParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentitySourceSaveIdentitySourceConfig: async (identitySourceConfigSaveParam: IdentitySourceConfigSaveParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'identitySourceConfigSaveParam' is not null or undefined
            assertParamExists('mgtIdentitySourceSaveIdentitySourceConfig', 'identitySourceConfigSaveParam', identitySourceConfigSaveParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/identity_source/save/config`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(identitySourceConfigSaveParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Update identity source
         * @param {IdentitySourceUpdateParam} identitySourceUpdateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentitySourceUpdateIdentitySource: async (identitySourceUpdateParam: IdentitySourceUpdateParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'identitySourceUpdateParam' is not null or undefined
            assertParamExists('mgtIdentitySourceUpdateIdentitySource', 'identitySourceUpdateParam', identitySourceUpdateParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/identity_source/update`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(identitySourceUpdateParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
    }
};

/**
 * IdentitySourceManagementApi - functional programming interface
 */
export const IdentitySourceManagementApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = IdentitySourceManagementApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary Create identity source
         * @param {IdentitySourceCreateParam} identitySourceCreateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtIdentitySourceCreateIdentitySource(identitySourceCreateParam: IdentitySourceCreateParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultIdentitySourceCreateResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtIdentitySourceCreateIdentitySource(identitySourceCreateParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['IdentitySourceManagementApi.mgtIdentitySourceCreateIdentitySource']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Delete identity source
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtIdentitySourceDeleteIdentitySource(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtIdentitySourceDeleteIdentitySource(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['IdentitySourceManagementApi.mgtIdentitySourceDeleteIdentitySource']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Disable identity source
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtIdentitySourceDisableIdentitySource(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtIdentitySourceDisableIdentitySource(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['IdentitySourceManagementApi.mgtIdentitySourceDisableIdentitySource']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Enable identity source
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtIdentitySourceEnableIdentitySource(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtIdentitySourceEnableIdentitySource(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['IdentitySourceManagementApi.mgtIdentitySourceEnableIdentitySource']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get identity provider
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtIdentitySourceGetIdentitySource(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultIdentitySourceGetResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtIdentitySourceGetIdentitySource(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['IdentitySourceManagementApi.mgtIdentitySourceGetIdentitySource']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get identity source configuration
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtIdentitySourceGetIdentitySourceConfig(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultIdentitySourceConfigGetResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtIdentitySourceGetIdentitySourceConfig(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['IdentitySourceManagementApi.mgtIdentitySourceGetIdentitySourceConfig']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Identity source list
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {string} [name] Identity source name
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtIdentitySourceGetIdentitySourceList(current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, name?: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultPageIdentitySourceListResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtIdentitySourceGetIdentitySourceList(current, pageSize, sorts, filters, name, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['IdentitySourceManagementApi.mgtIdentitySourceGetIdentitySourceList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Identity source configuration validation
         * @param {IdentitySourceConfigValidatorParam} identitySourceConfigValidatorParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtIdentitySourceIdentitySourceConfigValidator(identitySourceConfigValidatorParam: IdentitySourceConfigValidatorParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtIdentitySourceIdentitySourceConfigValidator(identitySourceConfigValidatorParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['IdentitySourceManagementApi.mgtIdentitySourceIdentitySourceConfigValidator']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Save Identity source configuration
         * @param {IdentitySourceConfigSaveParam} identitySourceConfigSaveParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtIdentitySourceSaveIdentitySourceConfig(identitySourceConfigSaveParam: IdentitySourceConfigSaveParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtIdentitySourceSaveIdentitySourceConfig(identitySourceConfigSaveParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['IdentitySourceManagementApi.mgtIdentitySourceSaveIdentitySourceConfig']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Update identity source
         * @param {IdentitySourceUpdateParam} identitySourceUpdateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtIdentitySourceUpdateIdentitySource(identitySourceUpdateParam: IdentitySourceUpdateParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtIdentitySourceUpdateIdentitySource(identitySourceUpdateParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['IdentitySourceManagementApi.mgtIdentitySourceUpdateIdentitySource']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * IdentitySourceManagementApi - factory interface
 */
export const IdentitySourceManagementApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = IdentitySourceManagementApiFp(configuration)
    return {
        /**
         *
         * @summary Create identity source
         * @param {IdentitySourceManagementApiMgtIdentitySourceCreateIdentitySourceRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentitySourceCreateIdentitySource(requestParameters: IdentitySourceManagementApiMgtIdentitySourceCreateIdentitySourceRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultIdentitySourceCreateResult> {
            return localVarFp.mgtIdentitySourceCreateIdentitySource(requestParameters.identitySourceCreateParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Delete identity source
         * @param {IdentitySourceManagementApiMgtIdentitySourceDeleteIdentitySourceRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentitySourceDeleteIdentitySource(requestParameters: IdentitySourceManagementApiMgtIdentitySourceDeleteIdentitySourceRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtIdentitySourceDeleteIdentitySource(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Disable identity source
         * @param {IdentitySourceManagementApiMgtIdentitySourceDisableIdentitySourceRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentitySourceDisableIdentitySource(requestParameters: IdentitySourceManagementApiMgtIdentitySourceDisableIdentitySourceRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtIdentitySourceDisableIdentitySource(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Enable identity source
         * @param {IdentitySourceManagementApiMgtIdentitySourceEnableIdentitySourceRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentitySourceEnableIdentitySource(requestParameters: IdentitySourceManagementApiMgtIdentitySourceEnableIdentitySourceRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtIdentitySourceEnableIdentitySource(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get identity provider
         * @param {IdentitySourceManagementApiMgtIdentitySourceGetIdentitySourceRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentitySourceGetIdentitySource(requestParameters: IdentitySourceManagementApiMgtIdentitySourceGetIdentitySourceRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultIdentitySourceGetResult> {
            return localVarFp.mgtIdentitySourceGetIdentitySource(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get identity source configuration
         * @param {IdentitySourceManagementApiMgtIdentitySourceGetIdentitySourceConfigRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentitySourceGetIdentitySourceConfig(requestParameters: IdentitySourceManagementApiMgtIdentitySourceGetIdentitySourceConfigRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultIdentitySourceConfigGetResult> {
            return localVarFp.mgtIdentitySourceGetIdentitySourceConfig(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Identity source list
         * @param {IdentitySourceManagementApiMgtIdentitySourceGetIdentitySourceListRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentitySourceGetIdentitySourceList(requestParameters: IdentitySourceManagementApiMgtIdentitySourceGetIdentitySourceListRequest = {}, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultPageIdentitySourceListResult> {
            return localVarFp.mgtIdentitySourceGetIdentitySourceList(requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, requestParameters.name, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Identity source configuration validation
         * @param {IdentitySourceManagementApiMgtIdentitySourceIdentitySourceConfigValidatorRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentitySourceIdentitySourceConfigValidator(requestParameters: IdentitySourceManagementApiMgtIdentitySourceIdentitySourceConfigValidatorRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtIdentitySourceIdentitySourceConfigValidator(requestParameters.identitySourceConfigValidatorParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Save Identity source configuration
         * @param {IdentitySourceManagementApiMgtIdentitySourceSaveIdentitySourceConfigRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentitySourceSaveIdentitySourceConfig(requestParameters: IdentitySourceManagementApiMgtIdentitySourceSaveIdentitySourceConfigRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtIdentitySourceSaveIdentitySourceConfig(requestParameters.identitySourceConfigSaveParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Update identity source
         * @param {IdentitySourceManagementApiMgtIdentitySourceUpdateIdentitySourceRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentitySourceUpdateIdentitySource(requestParameters: IdentitySourceManagementApiMgtIdentitySourceUpdateIdentitySourceRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtIdentitySourceUpdateIdentitySource(requestParameters.identitySourceUpdateParam, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for mgtIdentitySourceCreateIdentitySource operation in IdentitySourceManagementApi.
 */
export interface IdentitySourceManagementApiMgtIdentitySourceCreateIdentitySourceRequest {
    readonly identitySourceCreateParam: IdentitySourceCreateParam
}

/**
 * Request parameters for mgtIdentitySourceDeleteIdentitySource operation in IdentitySourceManagementApi.
 */
export interface IdentitySourceManagementApiMgtIdentitySourceDeleteIdentitySourceRequest {
    readonly id: string
}

/**
 * Request parameters for mgtIdentitySourceDisableIdentitySource operation in IdentitySourceManagementApi.
 */
export interface IdentitySourceManagementApiMgtIdentitySourceDisableIdentitySourceRequest {
    readonly id: string
}

/**
 * Request parameters for mgtIdentitySourceEnableIdentitySource operation in IdentitySourceManagementApi.
 */
export interface IdentitySourceManagementApiMgtIdentitySourceEnableIdentitySourceRequest {
    readonly id: string
}

/**
 * Request parameters for mgtIdentitySourceGetIdentitySource operation in IdentitySourceManagementApi.
 */
export interface IdentitySourceManagementApiMgtIdentitySourceGetIdentitySourceRequest {
    readonly id: string
}

/**
 * Request parameters for mgtIdentitySourceGetIdentitySourceConfig operation in IdentitySourceManagementApi.
 */
export interface IdentitySourceManagementApiMgtIdentitySourceGetIdentitySourceConfigRequest {
    readonly id: string
}

/**
 * Request parameters for mgtIdentitySourceGetIdentitySourceList operation in IdentitySourceManagementApi.
 */
export interface IdentitySourceManagementApiMgtIdentitySourceGetIdentitySourceListRequest {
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
     * Identity source name
     */
    readonly name?: string
}

/**
 * Request parameters for mgtIdentitySourceIdentitySourceConfigValidator operation in IdentitySourceManagementApi.
 */
export interface IdentitySourceManagementApiMgtIdentitySourceIdentitySourceConfigValidatorRequest {
    readonly identitySourceConfigValidatorParam: IdentitySourceConfigValidatorParam
}

/**
 * Request parameters for mgtIdentitySourceSaveIdentitySourceConfig operation in IdentitySourceManagementApi.
 */
export interface IdentitySourceManagementApiMgtIdentitySourceSaveIdentitySourceConfigRequest {
    readonly identitySourceConfigSaveParam: IdentitySourceConfigSaveParam
}

/**
 * Request parameters for mgtIdentitySourceUpdateIdentitySource operation in IdentitySourceManagementApi.
 */
export interface IdentitySourceManagementApiMgtIdentitySourceUpdateIdentitySourceRequest {
    readonly identitySourceUpdateParam: IdentitySourceUpdateParam
}

/**
 * IdentitySourceManagementApi - object-oriented interface
 */
export class IdentitySourceManagementApi extends BaseAPI {
    /**
     *
     * @summary Create identity source
     * @param {IdentitySourceManagementApiMgtIdentitySourceCreateIdentitySourceRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtIdentitySourceCreateIdentitySource(requestParameters: IdentitySourceManagementApiMgtIdentitySourceCreateIdentitySourceRequest, options?: RawAxiosRequestConfig) {
        return IdentitySourceManagementApiFp(this.configuration).mgtIdentitySourceCreateIdentitySource(requestParameters.identitySourceCreateParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Delete identity source
     * @param {IdentitySourceManagementApiMgtIdentitySourceDeleteIdentitySourceRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtIdentitySourceDeleteIdentitySource(requestParameters: IdentitySourceManagementApiMgtIdentitySourceDeleteIdentitySourceRequest, options?: RawAxiosRequestConfig) {
        return IdentitySourceManagementApiFp(this.configuration).mgtIdentitySourceDeleteIdentitySource(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Disable identity source
     * @param {IdentitySourceManagementApiMgtIdentitySourceDisableIdentitySourceRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtIdentitySourceDisableIdentitySource(requestParameters: IdentitySourceManagementApiMgtIdentitySourceDisableIdentitySourceRequest, options?: RawAxiosRequestConfig) {
        return IdentitySourceManagementApiFp(this.configuration).mgtIdentitySourceDisableIdentitySource(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Enable identity source
     * @param {IdentitySourceManagementApiMgtIdentitySourceEnableIdentitySourceRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtIdentitySourceEnableIdentitySource(requestParameters: IdentitySourceManagementApiMgtIdentitySourceEnableIdentitySourceRequest, options?: RawAxiosRequestConfig) {
        return IdentitySourceManagementApiFp(this.configuration).mgtIdentitySourceEnableIdentitySource(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get identity provider
     * @param {IdentitySourceManagementApiMgtIdentitySourceGetIdentitySourceRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtIdentitySourceGetIdentitySource(requestParameters: IdentitySourceManagementApiMgtIdentitySourceGetIdentitySourceRequest, options?: RawAxiosRequestConfig) {
        return IdentitySourceManagementApiFp(this.configuration).mgtIdentitySourceGetIdentitySource(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get identity source configuration
     * @param {IdentitySourceManagementApiMgtIdentitySourceGetIdentitySourceConfigRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtIdentitySourceGetIdentitySourceConfig(requestParameters: IdentitySourceManagementApiMgtIdentitySourceGetIdentitySourceConfigRequest, options?: RawAxiosRequestConfig) {
        return IdentitySourceManagementApiFp(this.configuration).mgtIdentitySourceGetIdentitySourceConfig(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Identity source list
     * @param {IdentitySourceManagementApiMgtIdentitySourceGetIdentitySourceListRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtIdentitySourceGetIdentitySourceList(requestParameters: IdentitySourceManagementApiMgtIdentitySourceGetIdentitySourceListRequest = {}, options?: RawAxiosRequestConfig) {
        return IdentitySourceManagementApiFp(this.configuration).mgtIdentitySourceGetIdentitySourceList(requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, requestParameters.name, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Identity source configuration validation
     * @param {IdentitySourceManagementApiMgtIdentitySourceIdentitySourceConfigValidatorRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtIdentitySourceIdentitySourceConfigValidator(requestParameters: IdentitySourceManagementApiMgtIdentitySourceIdentitySourceConfigValidatorRequest, options?: RawAxiosRequestConfig) {
        return IdentitySourceManagementApiFp(this.configuration).mgtIdentitySourceIdentitySourceConfigValidator(requestParameters.identitySourceConfigValidatorParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Save Identity source configuration
     * @param {IdentitySourceManagementApiMgtIdentitySourceSaveIdentitySourceConfigRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtIdentitySourceSaveIdentitySourceConfig(requestParameters: IdentitySourceManagementApiMgtIdentitySourceSaveIdentitySourceConfigRequest, options?: RawAxiosRequestConfig) {
        return IdentitySourceManagementApiFp(this.configuration).mgtIdentitySourceSaveIdentitySourceConfig(requestParameters.identitySourceConfigSaveParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Update identity source
     * @param {IdentitySourceManagementApiMgtIdentitySourceUpdateIdentitySourceRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtIdentitySourceUpdateIdentitySource(requestParameters: IdentitySourceManagementApiMgtIdentitySourceUpdateIdentitySourceRequest, options?: RawAxiosRequestConfig) {
        return IdentitySourceManagementApiFp(this.configuration).mgtIdentitySourceUpdateIdentitySource(requestParameters.identitySourceUpdateParam, options).then((request) => request(this.axios, this.basePath));
    }
}
