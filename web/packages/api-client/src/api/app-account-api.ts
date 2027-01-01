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
import type { ApiRestResultListAppAccount } from '../models';
// @ts-ignore
import type { ApiRestResultPageAppAccountListResult } from '../models';
// @ts-ignore
import type { AppAccountRequest } from '../models';
// @ts-ignore
import type { Filter } from '../models';
// @ts-ignore
import type { OpenApiResponsePageAppAccountListResult } from '../models';
// @ts-ignore
import type { OpenApiResponseVoid } from '../models';
// @ts-ignore
import type { OpenapiAppAccountCreateParam } from '../models';
// @ts-ignore
import type { Sort } from '../models';
/**
 * AppAccountApi - axios parameter creator
 */
export const AppAccountApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary Get app account list
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {string} [appId] appId
         * @param {string} [userId] User ID
         * @param {string} [username] Username
         * @param {string} [account] Account name
         * @param {string} [appName] App name
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppAccountGetAppAccountList: async (current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, appId?: string, userId?: string, username?: string, account?: string, appName?: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/account/list`;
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

            if (appId !== undefined) {
                localVarQueryParameter['appId'] = appId;
            }

            if (userId !== undefined) {
                localVarQueryParameter['userId'] = userId;
            }

            if (username !== undefined) {
                localVarQueryParameter['username'] = username;
            }

            if (account !== undefined) {
                localVarQueryParameter['account'] = account;
            }

            if (appName !== undefined) {
                localVarQueryParameter['appName'] = appName;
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
         * @summary Create app account
         * @param {OpenapiAppAccountCreateParam} openapiAppAccountCreateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiAppAccountCreateAppAccount: async (openapiAppAccountCreateParam: OpenapiAppAccountCreateParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'openapiAppAccountCreateParam' is not null or undefined
            assertParamExists('openapiAppAccountCreateAppAccount', 'openapiAppAccountCreateParam', openapiAppAccountCreateParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/account/app/account/create`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'POST', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            // authentication accessToken required
            await setApiKeyToObject(localVarHeaderParameter, "x-brainid-access-token", configuration)

            localVarHeaderParameter['Content-Type'] = 'application/json';
            localVarHeaderParameter['Accept'] = 'application/json';

            setSearchParams(localVarUrlObj, localVarQueryParameter);
            let headersFromBaseOptions = baseOptions && baseOptions.headers ? baseOptions.headers : {};
            localVarRequestOptions.headers = {...localVarHeaderParameter, ...headersFromBaseOptions, ...options.headers};
            localVarRequestOptions.data = serializeDataIfNeeded(openapiAppAccountCreateParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Delete app account
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiAppAccountDeleteAppAccount: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('openapiAppAccountDeleteAppAccount', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/account/app/account/delete/{id}`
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

            // authentication accessToken required
            await setApiKeyToObject(localVarHeaderParameter, "x-brainid-access-token", configuration)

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
         * @summary Get app account list
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {string} [appId] appId
         * @param {string} [userId] User ID
         * @param {string} [username] Username
         * @param {string} [account] Account name
         * @param {string} [appName] Application name
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiAppAccountGetAppAccountList: async (current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, appId?: string, userId?: string, username?: string, account?: string, appName?: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/account/app/account/list`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            // authentication accessToken required
            await setApiKeyToObject(localVarHeaderParameter, "x-brainid-access-token", configuration)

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

            if (appId !== undefined) {
                localVarQueryParameter['appId'] = appId;
            }

            if (userId !== undefined) {
                localVarQueryParameter['userId'] = userId;
            }

            if (username !== undefined) {
                localVarQueryParameter['username'] = username;
            }

            if (account !== undefined) {
                localVarQueryParameter['account'] = account;
            }

            if (appName !== undefined) {
                localVarQueryParameter['appName'] = appName;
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
         * @summary Create app account
         * @param {AppAccountRequest} appAccountRequest
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAppAccountCreateAppAccount: async (appAccountRequest: AppAccountRequest, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'appAccountRequest' is not null or undefined
            assertParamExists('ucAppAccountCreateAppAccount', 'appAccountRequest', appAccountRequest)
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/account/create`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(appAccountRequest, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Delete app account
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAppAccountDeleteAppAccount: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('ucAppAccountDeleteAppAccount', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/account/delete/{id}`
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
         * @summary Get current user app accounts
         * @param {string} appId
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAppAccountGetAppAccountList: async (appId: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'appId' is not null or undefined
            assertParamExists('ucAppAccountGetAppAccountList', 'appId', appId)
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/account/{appId}`
                .replace('{appId}', encodeURIComponent(String(appId)));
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
         * @summary Set app account as default
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAppAccountUpdateAppAccountSetDefault: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('ucAppAccountUpdateAppAccountSetDefault', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/account/activate_default/{id}`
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
         * @summary Clear default app account
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAppAccountUpdateAppAccountUnsetDefault: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('ucAppAccountUpdateAppAccountUnsetDefault', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/account/deactivate_default/{id}`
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
    }
};

/**
 * AppAccountApi - functional programming interface
 */
export const AppAccountApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = AppAccountApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary Get app account list
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {string} [appId] appId
         * @param {string} [userId] User ID
         * @param {string} [username] Username
         * @param {string} [account] Account name
         * @param {string} [appName] App name
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAppAccountGetAppAccountList(current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, appId?: string, userId?: string, username?: string, account?: string, appName?: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultPageAppAccountListResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAppAccountGetAppAccountList(current, pageSize, sorts, filters, appId, userId, username, account, appName, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppAccountApi.mgtAppAccountGetAppAccountList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Create app account
         * @param {OpenapiAppAccountCreateParam} openapiAppAccountCreateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async openapiAppAccountCreateAppAccount(openapiAppAccountCreateParam: OpenapiAppAccountCreateParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<OpenApiResponseVoid>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.openapiAppAccountCreateAppAccount(openapiAppAccountCreateParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppAccountApi.openapiAppAccountCreateAppAccount']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Delete app account
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async openapiAppAccountDeleteAppAccount(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<OpenApiResponseVoid>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.openapiAppAccountDeleteAppAccount(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppAccountApi.openapiAppAccountDeleteAppAccount']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get app account list
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {string} [appId] appId
         * @param {string} [userId] User ID
         * @param {string} [username] Username
         * @param {string} [account] Account name
         * @param {string} [appName] Application name
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async openapiAppAccountGetAppAccountList(current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, appId?: string, userId?: string, username?: string, account?: string, appName?: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<OpenApiResponsePageAppAccountListResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.openapiAppAccountGetAppAccountList(current, pageSize, sorts, filters, appId, userId, username, account, appName, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppAccountApi.openapiAppAccountGetAppAccountList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Create app account
         * @param {AppAccountRequest} appAccountRequest
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async ucAppAccountCreateAppAccount(appAccountRequest: AppAccountRequest, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.ucAppAccountCreateAppAccount(appAccountRequest, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppAccountApi.ucAppAccountCreateAppAccount']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Delete app account
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async ucAppAccountDeleteAppAccount(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.ucAppAccountDeleteAppAccount(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppAccountApi.ucAppAccountDeleteAppAccount']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get current user app accounts
         * @param {string} appId
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async ucAppAccountGetAppAccountList(appId: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultListAppAccount>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.ucAppAccountGetAppAccountList(appId, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppAccountApi.ucAppAccountGetAppAccountList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Set app account as default
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async ucAppAccountUpdateAppAccountSetDefault(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.ucAppAccountUpdateAppAccountSetDefault(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppAccountApi.ucAppAccountUpdateAppAccountSetDefault']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Clear default app account
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async ucAppAccountUpdateAppAccountUnsetDefault(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.ucAppAccountUpdateAppAccountUnsetDefault(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppAccountApi.ucAppAccountUpdateAppAccountUnsetDefault']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * AppAccountApi - factory interface
 */
export const AppAccountApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = AppAccountApiFp(configuration)
    return {
        /**
         *
         * @summary Get app account list
         * @param {AppAccountApiMgtAppAccountGetAppAccountListRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppAccountGetAppAccountList(requestParameters: AppAccountApiMgtAppAccountGetAppAccountListRequest = {}, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultPageAppAccountListResult> {
            return localVarFp.mgtAppAccountGetAppAccountList(requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, requestParameters.appId, requestParameters.userId, requestParameters.username, requestParameters.account, requestParameters.appName, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Create app account
         * @param {AppAccountApiOpenapiAppAccountCreateAppAccountRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiAppAccountCreateAppAccount(requestParameters: AppAccountApiOpenapiAppAccountCreateAppAccountRequest, options?: RawAxiosRequestConfig): AxiosPromise<OpenApiResponseVoid> {
            return localVarFp.openapiAppAccountCreateAppAccount(requestParameters.openapiAppAccountCreateParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Delete app account
         * @param {AppAccountApiOpenapiAppAccountDeleteAppAccountRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiAppAccountDeleteAppAccount(requestParameters: AppAccountApiOpenapiAppAccountDeleteAppAccountRequest, options?: RawAxiosRequestConfig): AxiosPromise<OpenApiResponseVoid> {
            return localVarFp.openapiAppAccountDeleteAppAccount(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get app account list
         * @param {AppAccountApiOpenapiAppAccountGetAppAccountListRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiAppAccountGetAppAccountList(requestParameters: AppAccountApiOpenapiAppAccountGetAppAccountListRequest = {}, options?: RawAxiosRequestConfig): AxiosPromise<OpenApiResponsePageAppAccountListResult> {
            return localVarFp.openapiAppAccountGetAppAccountList(requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, requestParameters.appId, requestParameters.userId, requestParameters.username, requestParameters.account, requestParameters.appName, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Create app account
         * @param {AppAccountApiUcAppAccountCreateAppAccountRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAppAccountCreateAppAccount(requestParameters: AppAccountApiUcAppAccountCreateAppAccountRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.ucAppAccountCreateAppAccount(requestParameters.appAccountRequest, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Delete app account
         * @param {AppAccountApiUcAppAccountDeleteAppAccountRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAppAccountDeleteAppAccount(requestParameters: AppAccountApiUcAppAccountDeleteAppAccountRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.ucAppAccountDeleteAppAccount(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get current user app accounts
         * @param {AppAccountApiUcAppAccountGetAppAccountListRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAppAccountGetAppAccountList(requestParameters: AppAccountApiUcAppAccountGetAppAccountListRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultListAppAccount> {
            return localVarFp.ucAppAccountGetAppAccountList(requestParameters.appId, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Set app account as default
         * @param {AppAccountApiUcAppAccountUpdateAppAccountSetDefaultRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAppAccountUpdateAppAccountSetDefault(requestParameters: AppAccountApiUcAppAccountUpdateAppAccountSetDefaultRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.ucAppAccountUpdateAppAccountSetDefault(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Clear default app account
         * @param {AppAccountApiUcAppAccountUpdateAppAccountUnsetDefaultRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAppAccountUpdateAppAccountUnsetDefault(requestParameters: AppAccountApiUcAppAccountUpdateAppAccountUnsetDefaultRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.ucAppAccountUpdateAppAccountUnsetDefault(requestParameters.id, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for mgtAppAccountGetAppAccountList operation in AppAccountApi.
 */
export interface AppAccountApiMgtAppAccountGetAppAccountListRequest {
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
     * appId
     */
    readonly appId?: string

    /**
     * User ID
     */
    readonly userId?: string

    /**
     * Username
     */
    readonly username?: string

    /**
     * Account name
     */
    readonly account?: string

    /**
     * App name
     */
    readonly appName?: string
}

/**
 * Request parameters for openapiAppAccountCreateAppAccount operation in AppAccountApi.
 */
export interface AppAccountApiOpenapiAppAccountCreateAppAccountRequest {
    readonly openapiAppAccountCreateParam: OpenapiAppAccountCreateParam
}

/**
 * Request parameters for openapiAppAccountDeleteAppAccount operation in AppAccountApi.
 */
export interface AppAccountApiOpenapiAppAccountDeleteAppAccountRequest {
    readonly id: string
}

/**
 * Request parameters for openapiAppAccountGetAppAccountList operation in AppAccountApi.
 */
export interface AppAccountApiOpenapiAppAccountGetAppAccountListRequest {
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
     * appId
     */
    readonly appId?: string

    /**
     * User ID
     */
    readonly userId?: string

    /**
     * Username
     */
    readonly username?: string

    /**
     * Account name
     */
    readonly account?: string

    /**
     * Application name
     */
    readonly appName?: string
}

/**
 * Request parameters for ucAppAccountCreateAppAccount operation in AppAccountApi.
 */
export interface AppAccountApiUcAppAccountCreateAppAccountRequest {
    readonly appAccountRequest: AppAccountRequest
}

/**
 * Request parameters for ucAppAccountDeleteAppAccount operation in AppAccountApi.
 */
export interface AppAccountApiUcAppAccountDeleteAppAccountRequest {
    readonly id: string
}

/**
 * Request parameters for ucAppAccountGetAppAccountList operation in AppAccountApi.
 */
export interface AppAccountApiUcAppAccountGetAppAccountListRequest {
    readonly appId: string
}

/**
 * Request parameters for ucAppAccountUpdateAppAccountSetDefault operation in AppAccountApi.
 */
export interface AppAccountApiUcAppAccountUpdateAppAccountSetDefaultRequest {
    readonly id: string
}

/**
 * Request parameters for ucAppAccountUpdateAppAccountUnsetDefault operation in AppAccountApi.
 */
export interface AppAccountApiUcAppAccountUpdateAppAccountUnsetDefaultRequest {
    readonly id: string
}

/**
 * AppAccountApi - object-oriented interface
 */
export class AppAccountApi extends BaseAPI {
    /**
     *
     * @summary Get app account list
     * @param {AppAccountApiMgtAppAccountGetAppAccountListRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAppAccountGetAppAccountList(requestParameters: AppAccountApiMgtAppAccountGetAppAccountListRequest = {}, options?: RawAxiosRequestConfig) {
        return AppAccountApiFp(this.configuration).mgtAppAccountGetAppAccountList(requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, requestParameters.appId, requestParameters.userId, requestParameters.username, requestParameters.account, requestParameters.appName, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Create app account
     * @param {AppAccountApiOpenapiAppAccountCreateAppAccountRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public openapiAppAccountCreateAppAccount(requestParameters: AppAccountApiOpenapiAppAccountCreateAppAccountRequest, options?: RawAxiosRequestConfig) {
        return AppAccountApiFp(this.configuration).openapiAppAccountCreateAppAccount(requestParameters.openapiAppAccountCreateParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Delete app account
     * @param {AppAccountApiOpenapiAppAccountDeleteAppAccountRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public openapiAppAccountDeleteAppAccount(requestParameters: AppAccountApiOpenapiAppAccountDeleteAppAccountRequest, options?: RawAxiosRequestConfig) {
        return AppAccountApiFp(this.configuration).openapiAppAccountDeleteAppAccount(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get app account list
     * @param {AppAccountApiOpenapiAppAccountGetAppAccountListRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public openapiAppAccountGetAppAccountList(requestParameters: AppAccountApiOpenapiAppAccountGetAppAccountListRequest = {}, options?: RawAxiosRequestConfig) {
        return AppAccountApiFp(this.configuration).openapiAppAccountGetAppAccountList(requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, requestParameters.appId, requestParameters.userId, requestParameters.username, requestParameters.account, requestParameters.appName, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Create app account
     * @param {AppAccountApiUcAppAccountCreateAppAccountRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public ucAppAccountCreateAppAccount(requestParameters: AppAccountApiUcAppAccountCreateAppAccountRequest, options?: RawAxiosRequestConfig) {
        return AppAccountApiFp(this.configuration).ucAppAccountCreateAppAccount(requestParameters.appAccountRequest, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Delete app account
     * @param {AppAccountApiUcAppAccountDeleteAppAccountRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public ucAppAccountDeleteAppAccount(requestParameters: AppAccountApiUcAppAccountDeleteAppAccountRequest, options?: RawAxiosRequestConfig) {
        return AppAccountApiFp(this.configuration).ucAppAccountDeleteAppAccount(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get current user app accounts
     * @param {AppAccountApiUcAppAccountGetAppAccountListRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public ucAppAccountGetAppAccountList(requestParameters: AppAccountApiUcAppAccountGetAppAccountListRequest, options?: RawAxiosRequestConfig) {
        return AppAccountApiFp(this.configuration).ucAppAccountGetAppAccountList(requestParameters.appId, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Set app account as default
     * @param {AppAccountApiUcAppAccountUpdateAppAccountSetDefaultRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public ucAppAccountUpdateAppAccountSetDefault(requestParameters: AppAccountApiUcAppAccountUpdateAppAccountSetDefaultRequest, options?: RawAxiosRequestConfig) {
        return AppAccountApiFp(this.configuration).ucAppAccountUpdateAppAccountSetDefault(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Clear default app account
     * @param {AppAccountApiUcAppAccountUpdateAppAccountUnsetDefaultRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public ucAppAccountUpdateAppAccountUnsetDefault(requestParameters: AppAccountApiUcAppAccountUpdateAppAccountUnsetDefaultRequest, options?: RawAxiosRequestConfig) {
        return AppAccountApiFp(this.configuration).ucAppAccountUpdateAppAccountUnsetDefault(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }
}
