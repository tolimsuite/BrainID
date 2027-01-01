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
import type { ApiRestResultAuthenticationPolicyResult } from '../models';
// @ts-ignore
import type { ApiRestResultBoolean } from '../models';
// @ts-ignore
import type { ApiRestResultListRegionOptionResult } from '../models';
// @ts-ignore
import type { ApiRestResultPageAuthenticationPolicyResult } from '../models';
// @ts-ignore
import type { ApiRestResultString } from '../models';
// @ts-ignore
import type { AuthenticationPolicySaveParam } from '../models';
// @ts-ignore
import type { Filter } from '../models';
// @ts-ignore
import type { Sort } from '../models';
/**
 * AuthenticationPolicyApi - axios parameter creator
 */
export const AuthenticationPolicyApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary Create authentication policy
         * @param {AuthenticationPolicySaveParam} authenticationPolicySaveParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAuthenticationPolicyCreatePolicy: async (authenticationPolicySaveParam: AuthenticationPolicySaveParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'authenticationPolicySaveParam' is not null or undefined
            assertParamExists('mgtAuthenticationPolicyCreatePolicy', 'authenticationPolicySaveParam', authenticationPolicySaveParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/authn/authentication_policy/create`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(authenticationPolicySaveParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Delete authentication policy
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAuthenticationPolicyDeletePolicy: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtAuthenticationPolicyDeletePolicy', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/authn/authentication_policy/delete/{id}`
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
         * @summary Disable authentication policy
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAuthenticationPolicyDisablePolicy: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtAuthenticationPolicyDisablePolicy', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/authn/authentication_policy/disable/{id}`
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
         * @summary Enable authentication policy
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAuthenticationPolicyEnablePolicy: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtAuthenticationPolicyEnablePolicy', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/authn/authentication_policy/enable/{id}`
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
         * @summary Get authentication policy
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAuthenticationPolicyGetPolicy: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtAuthenticationPolicyGetPolicy', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/authn/authentication_policy/get/{id}`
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
         * @summary Authentication policy list
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {string} [name] Policy name
         * @param {boolean} [enabled] Enabled state
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAuthenticationPolicyGetPolicyList: async (current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, name?: string, enabled?: boolean, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/authn/authentication_policy/list`;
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

            if (enabled !== undefined) {
                localVarQueryParameter['enabled'] = enabled;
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
         * @summary List selectable regions
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAuthenticationPolicyGetRegions: async (options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/authn/authentication_policy/regions`;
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
         * @summary Update authentication policy
         * @param {string} id
         * @param {AuthenticationPolicySaveParam} authenticationPolicySaveParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAuthenticationPolicyUpdatePolicy: async (id: string, authenticationPolicySaveParam: AuthenticationPolicySaveParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtAuthenticationPolicyUpdatePolicy', 'id', id)
            // verify required parameter 'authenticationPolicySaveParam' is not null or undefined
            assertParamExists('mgtAuthenticationPolicyUpdatePolicy', 'authenticationPolicySaveParam', authenticationPolicySaveParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/authn/authentication_policy/update/{id}`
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

            localVarHeaderParameter['Content-Type'] = 'application/json';
            localVarHeaderParameter['Accept'] = 'application/json';

            setSearchParams(localVarUrlObj, localVarQueryParameter);
            let headersFromBaseOptions = baseOptions && baseOptions.headers ? baseOptions.headers : {};
            localVarRequestOptions.headers = {...localVarHeaderParameter, ...headersFromBaseOptions, ...options.headers};
            localVarRequestOptions.data = serializeDataIfNeeded(authenticationPolicySaveParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
    }
};

/**
 * AuthenticationPolicyApi - functional programming interface
 */
export const AuthenticationPolicyApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = AuthenticationPolicyApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary Create authentication policy
         * @param {AuthenticationPolicySaveParam} authenticationPolicySaveParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAuthenticationPolicyCreatePolicy(authenticationPolicySaveParam: AuthenticationPolicySaveParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultString>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAuthenticationPolicyCreatePolicy(authenticationPolicySaveParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AuthenticationPolicyApi.mgtAuthenticationPolicyCreatePolicy']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Delete authentication policy
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAuthenticationPolicyDeletePolicy(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAuthenticationPolicyDeletePolicy(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AuthenticationPolicyApi.mgtAuthenticationPolicyDeletePolicy']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Disable authentication policy
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAuthenticationPolicyDisablePolicy(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAuthenticationPolicyDisablePolicy(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AuthenticationPolicyApi.mgtAuthenticationPolicyDisablePolicy']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Enable authentication policy
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAuthenticationPolicyEnablePolicy(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAuthenticationPolicyEnablePolicy(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AuthenticationPolicyApi.mgtAuthenticationPolicyEnablePolicy']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get authentication policy
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAuthenticationPolicyGetPolicy(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultAuthenticationPolicyResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAuthenticationPolicyGetPolicy(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AuthenticationPolicyApi.mgtAuthenticationPolicyGetPolicy']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Authentication policy list
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {string} [name] Policy name
         * @param {boolean} [enabled] Enabled state
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAuthenticationPolicyGetPolicyList(current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, name?: string, enabled?: boolean, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultPageAuthenticationPolicyResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAuthenticationPolicyGetPolicyList(current, pageSize, sorts, filters, name, enabled, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AuthenticationPolicyApi.mgtAuthenticationPolicyGetPolicyList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary List selectable regions
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAuthenticationPolicyGetRegions(options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultListRegionOptionResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAuthenticationPolicyGetRegions(options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AuthenticationPolicyApi.mgtAuthenticationPolicyGetRegions']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Update authentication policy
         * @param {string} id
         * @param {AuthenticationPolicySaveParam} authenticationPolicySaveParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAuthenticationPolicyUpdatePolicy(id: string, authenticationPolicySaveParam: AuthenticationPolicySaveParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAuthenticationPolicyUpdatePolicy(id, authenticationPolicySaveParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AuthenticationPolicyApi.mgtAuthenticationPolicyUpdatePolicy']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * AuthenticationPolicyApi - factory interface
 */
export const AuthenticationPolicyApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = AuthenticationPolicyApiFp(configuration)
    return {
        /**
         *
         * @summary Create authentication policy
         * @param {AuthenticationPolicyApiMgtAuthenticationPolicyCreatePolicyRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAuthenticationPolicyCreatePolicy(requestParameters: AuthenticationPolicyApiMgtAuthenticationPolicyCreatePolicyRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultString> {
            return localVarFp.mgtAuthenticationPolicyCreatePolicy(requestParameters.authenticationPolicySaveParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Delete authentication policy
         * @param {AuthenticationPolicyApiMgtAuthenticationPolicyDeletePolicyRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAuthenticationPolicyDeletePolicy(requestParameters: AuthenticationPolicyApiMgtAuthenticationPolicyDeletePolicyRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtAuthenticationPolicyDeletePolicy(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Disable authentication policy
         * @param {AuthenticationPolicyApiMgtAuthenticationPolicyDisablePolicyRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAuthenticationPolicyDisablePolicy(requestParameters: AuthenticationPolicyApiMgtAuthenticationPolicyDisablePolicyRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtAuthenticationPolicyDisablePolicy(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Enable authentication policy
         * @param {AuthenticationPolicyApiMgtAuthenticationPolicyEnablePolicyRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAuthenticationPolicyEnablePolicy(requestParameters: AuthenticationPolicyApiMgtAuthenticationPolicyEnablePolicyRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtAuthenticationPolicyEnablePolicy(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get authentication policy
         * @param {AuthenticationPolicyApiMgtAuthenticationPolicyGetPolicyRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAuthenticationPolicyGetPolicy(requestParameters: AuthenticationPolicyApiMgtAuthenticationPolicyGetPolicyRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultAuthenticationPolicyResult> {
            return localVarFp.mgtAuthenticationPolicyGetPolicy(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Authentication policy list
         * @param {AuthenticationPolicyApiMgtAuthenticationPolicyGetPolicyListRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAuthenticationPolicyGetPolicyList(requestParameters: AuthenticationPolicyApiMgtAuthenticationPolicyGetPolicyListRequest = {}, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultPageAuthenticationPolicyResult> {
            return localVarFp.mgtAuthenticationPolicyGetPolicyList(requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, requestParameters.name, requestParameters.enabled, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary List selectable regions
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAuthenticationPolicyGetRegions(options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultListRegionOptionResult> {
            return localVarFp.mgtAuthenticationPolicyGetRegions(options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Update authentication policy
         * @param {AuthenticationPolicyApiMgtAuthenticationPolicyUpdatePolicyRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAuthenticationPolicyUpdatePolicy(requestParameters: AuthenticationPolicyApiMgtAuthenticationPolicyUpdatePolicyRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtAuthenticationPolicyUpdatePolicy(requestParameters.id, requestParameters.authenticationPolicySaveParam, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for mgtAuthenticationPolicyCreatePolicy operation in AuthenticationPolicyApi.
 */
export interface AuthenticationPolicyApiMgtAuthenticationPolicyCreatePolicyRequest {
    readonly authenticationPolicySaveParam: AuthenticationPolicySaveParam
}

/**
 * Request parameters for mgtAuthenticationPolicyDeletePolicy operation in AuthenticationPolicyApi.
 */
export interface AuthenticationPolicyApiMgtAuthenticationPolicyDeletePolicyRequest {
    readonly id: string
}

/**
 * Request parameters for mgtAuthenticationPolicyDisablePolicy operation in AuthenticationPolicyApi.
 */
export interface AuthenticationPolicyApiMgtAuthenticationPolicyDisablePolicyRequest {
    readonly id: string
}

/**
 * Request parameters for mgtAuthenticationPolicyEnablePolicy operation in AuthenticationPolicyApi.
 */
export interface AuthenticationPolicyApiMgtAuthenticationPolicyEnablePolicyRequest {
    readonly id: string
}

/**
 * Request parameters for mgtAuthenticationPolicyGetPolicy operation in AuthenticationPolicyApi.
 */
export interface AuthenticationPolicyApiMgtAuthenticationPolicyGetPolicyRequest {
    readonly id: string
}

/**
 * Request parameters for mgtAuthenticationPolicyGetPolicyList operation in AuthenticationPolicyApi.
 */
export interface AuthenticationPolicyApiMgtAuthenticationPolicyGetPolicyListRequest {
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
     * Policy name
     */
    readonly name?: string

    /**
     * Enabled state
     */
    readonly enabled?: boolean
}

/**
 * Request parameters for mgtAuthenticationPolicyUpdatePolicy operation in AuthenticationPolicyApi.
 */
export interface AuthenticationPolicyApiMgtAuthenticationPolicyUpdatePolicyRequest {
    readonly id: string

    readonly authenticationPolicySaveParam: AuthenticationPolicySaveParam
}

/**
 * AuthenticationPolicyApi - object-oriented interface
 */
export class AuthenticationPolicyApi extends BaseAPI {
    /**
     *
     * @summary Create authentication policy
     * @param {AuthenticationPolicyApiMgtAuthenticationPolicyCreatePolicyRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAuthenticationPolicyCreatePolicy(requestParameters: AuthenticationPolicyApiMgtAuthenticationPolicyCreatePolicyRequest, options?: RawAxiosRequestConfig) {
        return AuthenticationPolicyApiFp(this.configuration).mgtAuthenticationPolicyCreatePolicy(requestParameters.authenticationPolicySaveParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Delete authentication policy
     * @param {AuthenticationPolicyApiMgtAuthenticationPolicyDeletePolicyRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAuthenticationPolicyDeletePolicy(requestParameters: AuthenticationPolicyApiMgtAuthenticationPolicyDeletePolicyRequest, options?: RawAxiosRequestConfig) {
        return AuthenticationPolicyApiFp(this.configuration).mgtAuthenticationPolicyDeletePolicy(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Disable authentication policy
     * @param {AuthenticationPolicyApiMgtAuthenticationPolicyDisablePolicyRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAuthenticationPolicyDisablePolicy(requestParameters: AuthenticationPolicyApiMgtAuthenticationPolicyDisablePolicyRequest, options?: RawAxiosRequestConfig) {
        return AuthenticationPolicyApiFp(this.configuration).mgtAuthenticationPolicyDisablePolicy(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Enable authentication policy
     * @param {AuthenticationPolicyApiMgtAuthenticationPolicyEnablePolicyRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAuthenticationPolicyEnablePolicy(requestParameters: AuthenticationPolicyApiMgtAuthenticationPolicyEnablePolicyRequest, options?: RawAxiosRequestConfig) {
        return AuthenticationPolicyApiFp(this.configuration).mgtAuthenticationPolicyEnablePolicy(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get authentication policy
     * @param {AuthenticationPolicyApiMgtAuthenticationPolicyGetPolicyRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAuthenticationPolicyGetPolicy(requestParameters: AuthenticationPolicyApiMgtAuthenticationPolicyGetPolicyRequest, options?: RawAxiosRequestConfig) {
        return AuthenticationPolicyApiFp(this.configuration).mgtAuthenticationPolicyGetPolicy(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Authentication policy list
     * @param {AuthenticationPolicyApiMgtAuthenticationPolicyGetPolicyListRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAuthenticationPolicyGetPolicyList(requestParameters: AuthenticationPolicyApiMgtAuthenticationPolicyGetPolicyListRequest = {}, options?: RawAxiosRequestConfig) {
        return AuthenticationPolicyApiFp(this.configuration).mgtAuthenticationPolicyGetPolicyList(requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, requestParameters.name, requestParameters.enabled, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary List selectable regions
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAuthenticationPolicyGetRegions(options?: RawAxiosRequestConfig) {
        return AuthenticationPolicyApiFp(this.configuration).mgtAuthenticationPolicyGetRegions(options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Update authentication policy
     * @param {AuthenticationPolicyApiMgtAuthenticationPolicyUpdatePolicyRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAuthenticationPolicyUpdatePolicy(requestParameters: AuthenticationPolicyApiMgtAuthenticationPolicyUpdatePolicyRequest, options?: RawAxiosRequestConfig) {
        return AuthenticationPolicyApiFp(this.configuration).mgtAuthenticationPolicyUpdatePolicy(requestParameters.id, requestParameters.authenticationPolicySaveParam, options).then((request) => request(this.axios, this.basePath));
    }
}
