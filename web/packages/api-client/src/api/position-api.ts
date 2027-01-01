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
import type { ApiRestResultListPositionResult } from '../models';
// @ts-ignore
import type { ApiRestResultPagePositionMemberListResult } from '../models';
// @ts-ignore
import type { ApiRestResultPagePositionResult } from '../models';
// @ts-ignore
import type { ApiRestResultPositionResult } from '../models';
// @ts-ignore
import type { PositionCreateParam } from '../models';
// @ts-ignore
import type { PositionUpdateParam } from '../models';
/**
 * PositionApi - axios parameter creator
 */
export const PositionApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary Get position list
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {string} [name] Position name
         * @param {string} [code] Position code
         * @param {boolean} [enabled] Enabled state
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtPositionGetPositionList: async (current?: number, pageSize?: number, name?: string, code?: string, enabled?: boolean, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/position/list`;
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

            if (name !== undefined) {
                localVarQueryParameter['name'] = name;
            }

            if (code !== undefined) {
                localVarQueryParameter['code'] = code;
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
         * @summary Create position
         * @param {PositionCreateParam} positionCreateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtPositionCreatePosition: async (positionCreateParam: PositionCreateParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'positionCreateParam' is not null or undefined
            assertParamExists('mgtPositionCreatePosition', 'positionCreateParam', positionCreateParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/position/create`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(positionCreateParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Update position
         * @param {PositionUpdateParam} positionUpdateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtPositionUpdatePosition: async (positionUpdateParam: PositionUpdateParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'positionUpdateParam' is not null or undefined
            assertParamExists('mgtPositionUpdatePosition', 'positionUpdateParam', positionUpdateParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/position/update`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(positionUpdateParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Get position details
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtPositionGetPosition: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtPositionGetPosition', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/position/get/{id}`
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
         * @summary Delete position
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtPositionDeletePosition: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtPositionDeletePosition', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/position/delete/{id}`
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
         * @summary Enable position
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtPositionEnablePosition: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtPositionEnablePosition', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/position/enable/{id}`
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
         * @summary Disable position
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtPositionDisablePosition: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtPositionDisablePosition', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/position/disable/{id}`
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
         * @summary Get position members
         * @param {string} id
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {string} [fullName] Full name
         * @param {string} [keyword] Keyword
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtPositionGetPositionMembers: async (id: string, current?: number, pageSize?: number, fullName?: string, keyword?: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtPositionGetPositionMembers', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/position/{id}/member_list`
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

            if (current !== undefined) {
                localVarQueryParameter['current'] = current;
            }

            if (pageSize !== undefined) {
                localVarQueryParameter['pageSize'] = pageSize;
            }

            if (fullName !== undefined) {
                localVarQueryParameter['fullName'] = fullName;
            }

            if (keyword !== undefined) {
                localVarQueryParameter['keyword'] = keyword;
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
         * @summary Add position members
         * @param {string} id
         * @param {Array<string>} userIds User ID list
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtPositionAddPositionMembers: async (id: string, userIds: Array<string>, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtPositionAddPositionMembers', 'id', id)
            // verify required parameter 'userIds' is not null or undefined
            assertParamExists('mgtPositionAddPositionMembers', 'userIds', userIds)
            const localVarPath = `/apis/brainid.tolim.cn/v1/position/add_member/{id}`
                .replace('{id}', encodeURIComponent(String(id)));
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'POST', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            if (userIds) {
                localVarQueryParameter['userIds'] = userIds;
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
         * @summary Remove position members
         * @param {string} id
         * @param {Array<string>} userIds User ID list
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtPositionRemovePositionMembers: async (id: string, userIds: Array<string>, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtPositionRemovePositionMembers', 'id', id)
            // verify required parameter 'userIds' is not null or undefined
            assertParamExists('mgtPositionRemovePositionMembers', 'userIds', userIds)
            const localVarPath = `/apis/brainid.tolim.cn/v1/position/remove_member/{id}`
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

            if (userIds) {
                localVarQueryParameter['userIds'] = userIds;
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
         * @summary Get user positions
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtPositionGetUserPositions: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtPositionGetUserPositions', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/position/user/{id}`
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
    }
};

/**
 * PositionApi - functional programming interface
 */
export const PositionApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = PositionApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary Get position list
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {string} [name] Position name
         * @param {string} [code] Position code
         * @param {boolean} [enabled] Enabled state
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtPositionGetPositionList(current?: number, pageSize?: number, name?: string, code?: string, enabled?: boolean, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultPagePositionResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtPositionGetPositionList(current, pageSize, name, code, enabled, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['PositionApi.mgtPositionGetPositionList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Create position
         * @param {PositionCreateParam} positionCreateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtPositionCreatePosition(positionCreateParam: PositionCreateParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtPositionCreatePosition(positionCreateParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['PositionApi.mgtPositionCreatePosition']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Update position
         * @param {PositionUpdateParam} positionUpdateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtPositionUpdatePosition(positionUpdateParam: PositionUpdateParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtPositionUpdatePosition(positionUpdateParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['PositionApi.mgtPositionUpdatePosition']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get position details
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtPositionGetPosition(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultPositionResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtPositionGetPosition(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['PositionApi.mgtPositionGetPosition']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Delete position
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtPositionDeletePosition(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtPositionDeletePosition(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['PositionApi.mgtPositionDeletePosition']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Enable position
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtPositionEnablePosition(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtPositionEnablePosition(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['PositionApi.mgtPositionEnablePosition']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Disable position
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtPositionDisablePosition(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtPositionDisablePosition(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['PositionApi.mgtPositionDisablePosition']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get position members
         * @param {string} id
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {string} [fullName] Full name
         * @param {string} [keyword] Keyword
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtPositionGetPositionMembers(id: string, current?: number, pageSize?: number, fullName?: string, keyword?: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultPagePositionMemberListResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtPositionGetPositionMembers(id, current, pageSize, fullName, keyword, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['PositionApi.mgtPositionGetPositionMembers']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Add position members
         * @param {string} id
         * @param {Array<string>} userIds User ID list
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtPositionAddPositionMembers(id: string, userIds: Array<string>, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtPositionAddPositionMembers(id, userIds, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['PositionApi.mgtPositionAddPositionMembers']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Remove position members
         * @param {string} id
         * @param {Array<string>} userIds User ID list
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtPositionRemovePositionMembers(id: string, userIds: Array<string>, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtPositionRemovePositionMembers(id, userIds, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['PositionApi.mgtPositionRemovePositionMembers']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get user positions
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtPositionGetUserPositions(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultListPositionResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtPositionGetUserPositions(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['PositionApi.mgtPositionGetUserPositions']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * PositionApi - factory interface
 */
export const PositionApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = PositionApiFp(configuration)
    return {
        /**
         *
         * @summary Get position list
         * @param {PositionApiMgtPositionGetPositionListRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtPositionGetPositionList(requestParameters: PositionApiMgtPositionGetPositionListRequest = {}, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultPagePositionResult> {
            return localVarFp.mgtPositionGetPositionList(requestParameters.current, requestParameters.pageSize, requestParameters.name, requestParameters.code, requestParameters.enabled, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Create position
         * @param {PositionApiMgtPositionCreatePositionRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtPositionCreatePosition(requestParameters: PositionApiMgtPositionCreatePositionRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtPositionCreatePosition(requestParameters.positionCreateParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Update position
         * @param {PositionApiMgtPositionUpdatePositionRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtPositionUpdatePosition(requestParameters: PositionApiMgtPositionUpdatePositionRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtPositionUpdatePosition(requestParameters.positionUpdateParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get position details
         * @param {PositionApiMgtPositionGetPositionRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtPositionGetPosition(requestParameters: PositionApiMgtPositionGetPositionRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultPositionResult> {
            return localVarFp.mgtPositionGetPosition(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Delete position
         * @param {PositionApiMgtPositionDeletePositionRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtPositionDeletePosition(requestParameters: PositionApiMgtPositionDeletePositionRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtPositionDeletePosition(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Enable position
         * @param {PositionApiMgtPositionEnablePositionRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtPositionEnablePosition(requestParameters: PositionApiMgtPositionEnablePositionRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtPositionEnablePosition(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Disable position
         * @param {PositionApiMgtPositionDisablePositionRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtPositionDisablePosition(requestParameters: PositionApiMgtPositionDisablePositionRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtPositionDisablePosition(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get position members
         * @param {PositionApiMgtPositionGetPositionMembersRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtPositionGetPositionMembers(requestParameters: PositionApiMgtPositionGetPositionMembersRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultPagePositionMemberListResult> {
            return localVarFp.mgtPositionGetPositionMembers(requestParameters.id, requestParameters.current, requestParameters.pageSize, requestParameters.fullName, requestParameters.keyword, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Add position members
         * @param {PositionApiMgtPositionAddPositionMembersRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtPositionAddPositionMembers(requestParameters: PositionApiMgtPositionAddPositionMembersRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtPositionAddPositionMembers(requestParameters.id, requestParameters.userIds, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Remove position members
         * @param {PositionApiMgtPositionRemovePositionMembersRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtPositionRemovePositionMembers(requestParameters: PositionApiMgtPositionRemovePositionMembersRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtPositionRemovePositionMembers(requestParameters.id, requestParameters.userIds, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get user positions
         * @param {PositionApiMgtPositionGetUserPositionsRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtPositionGetUserPositions(requestParameters: PositionApiMgtPositionGetUserPositionsRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultListPositionResult> {
            return localVarFp.mgtPositionGetUserPositions(requestParameters.id, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for mgtPositionGetPositionList operation in PositionApi.
 */
export interface PositionApiMgtPositionGetPositionListRequest {
    /**
     * Current page, defaults to the first page
     */
    readonly current?: number

    /**
     * Page size, defaults to ten
     */
    readonly pageSize?: number

    /**
     * Position name
     */
    readonly name?: string

    /**
     * Position code
     */
    readonly code?: string

    /**
     * Enabled state
     */
    readonly enabled?: boolean
}

/**
 * Request parameters for mgtPositionCreatePosition operation in PositionApi.
 */
export interface PositionApiMgtPositionCreatePositionRequest {
    readonly positionCreateParam: PositionCreateParam
}

/**
 * Request parameters for mgtPositionUpdatePosition operation in PositionApi.
 */
export interface PositionApiMgtPositionUpdatePositionRequest {
    readonly positionUpdateParam: PositionUpdateParam
}

/**
 * Request parameters for mgtPositionGetPosition operation in PositionApi.
 */
export interface PositionApiMgtPositionGetPositionRequest {
    readonly id: string
}

/**
 * Request parameters for mgtPositionDeletePosition operation in PositionApi.
 */
export interface PositionApiMgtPositionDeletePositionRequest {
    readonly id: string
}

/**
 * Request parameters for mgtPositionEnablePosition operation in PositionApi.
 */
export interface PositionApiMgtPositionEnablePositionRequest {
    readonly id: string
}

/**
 * Request parameters for mgtPositionDisablePosition operation in PositionApi.
 */
export interface PositionApiMgtPositionDisablePositionRequest {
    readonly id: string
}

/**
 * Request parameters for mgtPositionGetPositionMembers operation in PositionApi.
 */
export interface PositionApiMgtPositionGetPositionMembersRequest {
    readonly id: string

    /**
     * Current page, defaults to the first page
     */
    readonly current?: number

    /**
     * Page size, defaults to ten
     */
    readonly pageSize?: number

    /**
     * Full name
     */
    readonly fullName?: string

    /**
     * Keyword
     */
    readonly keyword?: string
}

/**
 * Request parameters for mgtPositionAddPositionMembers operation in PositionApi.
 */
export interface PositionApiMgtPositionAddPositionMembersRequest {
    readonly id: string

    /**
     * User ID list
     */
    readonly userIds: Array<string>
}

/**
 * Request parameters for mgtPositionRemovePositionMembers operation in PositionApi.
 */
export interface PositionApiMgtPositionRemovePositionMembersRequest {
    readonly id: string

    /**
     * User ID list
     */
    readonly userIds: Array<string>
}

/**
 * Request parameters for mgtPositionGetUserPositions operation in PositionApi.
 */
export interface PositionApiMgtPositionGetUserPositionsRequest {
    readonly id: string
}

/**
 * PositionApi - object-oriented interface
 */
export class PositionApi extends BaseAPI {
    /**
     *
     * @summary Get position list
     * @param {PositionApiMgtPositionGetPositionListRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtPositionGetPositionList(requestParameters: PositionApiMgtPositionGetPositionListRequest = {}, options?: RawAxiosRequestConfig) {
        return PositionApiFp(this.configuration).mgtPositionGetPositionList(requestParameters.current, requestParameters.pageSize, requestParameters.name, requestParameters.code, requestParameters.enabled, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Create position
     * @param {PositionApiMgtPositionCreatePositionRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtPositionCreatePosition(requestParameters: PositionApiMgtPositionCreatePositionRequest, options?: RawAxiosRequestConfig) {
        return PositionApiFp(this.configuration).mgtPositionCreatePosition(requestParameters.positionCreateParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Update position
     * @param {PositionApiMgtPositionUpdatePositionRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtPositionUpdatePosition(requestParameters: PositionApiMgtPositionUpdatePositionRequest, options?: RawAxiosRequestConfig) {
        return PositionApiFp(this.configuration).mgtPositionUpdatePosition(requestParameters.positionUpdateParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get position details
     * @param {PositionApiMgtPositionGetPositionRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtPositionGetPosition(requestParameters: PositionApiMgtPositionGetPositionRequest, options?: RawAxiosRequestConfig) {
        return PositionApiFp(this.configuration).mgtPositionGetPosition(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Delete position
     * @param {PositionApiMgtPositionDeletePositionRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtPositionDeletePosition(requestParameters: PositionApiMgtPositionDeletePositionRequest, options?: RawAxiosRequestConfig) {
        return PositionApiFp(this.configuration).mgtPositionDeletePosition(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Enable position
     * @param {PositionApiMgtPositionEnablePositionRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtPositionEnablePosition(requestParameters: PositionApiMgtPositionEnablePositionRequest, options?: RawAxiosRequestConfig) {
        return PositionApiFp(this.configuration).mgtPositionEnablePosition(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Disable position
     * @param {PositionApiMgtPositionDisablePositionRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtPositionDisablePosition(requestParameters: PositionApiMgtPositionDisablePositionRequest, options?: RawAxiosRequestConfig) {
        return PositionApiFp(this.configuration).mgtPositionDisablePosition(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get position members
     * @param {PositionApiMgtPositionGetPositionMembersRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtPositionGetPositionMembers(requestParameters: PositionApiMgtPositionGetPositionMembersRequest, options?: RawAxiosRequestConfig) {
        return PositionApiFp(this.configuration).mgtPositionGetPositionMembers(requestParameters.id, requestParameters.current, requestParameters.pageSize, requestParameters.fullName, requestParameters.keyword, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Add position members
     * @param {PositionApiMgtPositionAddPositionMembersRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtPositionAddPositionMembers(requestParameters: PositionApiMgtPositionAddPositionMembersRequest, options?: RawAxiosRequestConfig) {
        return PositionApiFp(this.configuration).mgtPositionAddPositionMembers(requestParameters.id, requestParameters.userIds, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Remove position members
     * @param {PositionApiMgtPositionRemovePositionMembersRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtPositionRemovePositionMembers(requestParameters: PositionApiMgtPositionRemovePositionMembersRequest, options?: RawAxiosRequestConfig) {
        return PositionApiFp(this.configuration).mgtPositionRemovePositionMembers(requestParameters.id, requestParameters.userIds, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get user positions
     * @param {PositionApiMgtPositionGetUserPositionsRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtPositionGetUserPositions(requestParameters: PositionApiMgtPositionGetUserPositionsRequest, options?: RawAxiosRequestConfig) {
        return PositionApiFp(this.configuration).mgtPositionGetUserPositions(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }
}
