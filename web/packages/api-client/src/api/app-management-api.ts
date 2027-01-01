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
import type { ApiRestResultAppCreateResult } from '../models';
// @ts-ignore
import type { ApiRestResultAppGetResult } from '../models';
// @ts-ignore
import type { ApiRestResultBoolean } from '../models';
// @ts-ignore
import type { ApiRestResultListAppGroupListResult } from '../models';
// @ts-ignore
import type { ApiRestResultObject } from '../models';
// @ts-ignore
import type { ApiRestResultPageGetAppListResult } from '../models';
// @ts-ignore
import type { ApiRestResultString } from '../models';
// @ts-ignore
import type { AppCreateParam } from '../models';
// @ts-ignore
import type { AppSaveConfigParam } from '../models';
// @ts-ignore
import type { AppUpdateParam } from '../models';
// @ts-ignore
import type { Filter } from '../models';
// @ts-ignore
import type { Sort } from '../models';
/**
 * AppManagementApi - axios parameter creator
 */
export const AppManagementApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary Create app
         * @param {AppCreateParam} appCreateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppCreateApp: async (appCreateParam: AppCreateParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'appCreateParam' is not null or undefined
            assertParamExists('mgtAppCreateApp', 'appCreateParam', appCreateParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/create`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(appCreateParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Delete app
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppDeleteApp: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtAppDeleteApp', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/delete/{id}`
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
         * @summary Disable app
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppDisableIdentitySource: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtAppDisableIdentitySource', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/disable/{id}`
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
         * @summary Enable app
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppEnableIdentitySource: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtAppEnableIdentitySource', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/enable/{id}`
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
         * @summary Get app details
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppGetApp: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtAppGetApp', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/get/{id}`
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
         * @summary Get app configuration
         * @param {string} appId
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppGetAppConfig: async (appId: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'appId' is not null or undefined
            assertParamExists('mgtAppGetAppConfig', 'appId', appId)
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/get/config/{appId}`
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
         * @summary Save app configuration
         * @param {AppSaveConfigParam} appSaveConfigParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppSaveAppConfig: async (appSaveConfigParam: AppSaveConfigParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'appSaveConfigParam' is not null or undefined
            assertParamExists('mgtAppSaveAppConfig', 'appSaveConfigParam', appSaveConfigParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/save/config`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(appSaveConfigParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Update app
         * @param {AppUpdateParam} appUpdateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppUpdateApp: async (appUpdateParam: AppUpdateParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'appUpdateParam' is not null or undefined
            assertParamExists('mgtAppUpdateApp', 'appUpdateParam', appUpdateParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/update`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(appUpdateParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Get app count
         * @param {string} groupId
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAppGetAppCount: async (groupId: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'groupId' is not null or undefined
            assertParamExists('ucAppGetAppCount', 'groupId', groupId)
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/count`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            if (groupId !== undefined) {
                localVarQueryParameter['groupId'] = groupId;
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
         * @summary Get grouped app list
         * @param {string} [name] Group name
         * @param {string} [appName] App name
         * @param {string} [code] Group code
         * @param {UcAppGetAppGroupListTypeEnum} [type] Group type
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAppGetAppGroupList: async (name?: string, appName?: string, code?: string, type?: UcAppGetAppGroupListTypeEnum, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/group_list`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            if (name !== undefined) {
                localVarQueryParameter['name'] = name;
            }

            if (appName !== undefined) {
                localVarQueryParameter['appName'] = appName;
            }

            if (code !== undefined) {
                localVarQueryParameter['code'] = code;
            }

            if (type !== undefined) {
                localVarQueryParameter['type'] = type;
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
         * @summary Get app list
         * @param {string} [name] App name
         * @param {string} [groupId] App group ID
         * @param {UcAppGetAppListProtocolEnum} [protocol] App protocol
         * @param {UcAppGetAppListLoginStateEnum} [loginState] Login history filter
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAppGetAppList: async (name?: string, groupId?: string, protocol?: UcAppGetAppListProtocolEnum, loginState?: UcAppGetAppListLoginStateEnum, current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/list`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            if (name !== undefined) {
                localVarQueryParameter['name'] = name;
            }

            if (groupId !== undefined) {
                localVarQueryParameter['groupId'] = groupId;
            }

            if (protocol !== undefined) {
                localVarQueryParameter['protocol'] = protocol;
            }

            if (loginState !== undefined) {
                localVarQueryParameter['loginState'] = loginState;
            }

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
 * AppManagementApi - functional programming interface
 */
export const AppManagementApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = AppManagementApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary Create app
         * @param {AppCreateParam} appCreateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAppCreateApp(appCreateParam: AppCreateParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultAppCreateResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAppCreateApp(appCreateParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppManagementApi.mgtAppCreateApp']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Delete app
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAppDeleteApp(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAppDeleteApp(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppManagementApi.mgtAppDeleteApp']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Disable app
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAppDisableIdentitySource(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAppDisableIdentitySource(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppManagementApi.mgtAppDisableIdentitySource']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Enable app
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAppEnableIdentitySource(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAppEnableIdentitySource(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppManagementApi.mgtAppEnableIdentitySource']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get app details
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAppGetApp(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultAppGetResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAppGetApp(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppManagementApi.mgtAppGetApp']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get app configuration
         * @param {string} appId
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAppGetAppConfig(appId: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultObject>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAppGetAppConfig(appId, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppManagementApi.mgtAppGetAppConfig']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Save app configuration
         * @param {AppSaveConfigParam} appSaveConfigParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAppSaveAppConfig(appSaveConfigParam: AppSaveConfigParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAppSaveAppConfig(appSaveConfigParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppManagementApi.mgtAppSaveAppConfig']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Update app
         * @param {AppUpdateParam} appUpdateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAppUpdateApp(appUpdateParam: AppUpdateParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAppUpdateApp(appUpdateParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppManagementApi.mgtAppUpdateApp']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get app count
         * @param {string} groupId
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async ucAppGetAppCount(groupId: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultString>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.ucAppGetAppCount(groupId, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppManagementApi.ucAppGetAppCount']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get grouped app list
         * @param {string} [name] Group name
         * @param {string} [appName] App name
         * @param {string} [code] Group code
         * @param {UcAppGetAppGroupListTypeEnum} [type] Group type
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async ucAppGetAppGroupList(name?: string, appName?: string, code?: string, type?: UcAppGetAppGroupListTypeEnum, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultListAppGroupListResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.ucAppGetAppGroupList(name, appName, code, type, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppManagementApi.ucAppGetAppGroupList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get app list
         * @param {string} [name] App name
         * @param {string} [groupId] App group ID
         * @param {UcAppGetAppListProtocolEnum} [protocol] App protocol
         * @param {UcAppGetAppListLoginStateEnum} [loginState] Login history filter
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async ucAppGetAppList(name?: string, groupId?: string, protocol?: UcAppGetAppListProtocolEnum, loginState?: UcAppGetAppListLoginStateEnum, current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultPageGetAppListResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.ucAppGetAppList(name, groupId, protocol, loginState, current, pageSize, sorts, filters, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppManagementApi.ucAppGetAppList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * AppManagementApi - factory interface
 */
export const AppManagementApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = AppManagementApiFp(configuration)
    return {
        /**
         *
         * @summary Create app
         * @param {AppManagementApiMgtAppCreateAppRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppCreateApp(requestParameters: AppManagementApiMgtAppCreateAppRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultAppCreateResult> {
            return localVarFp.mgtAppCreateApp(requestParameters.appCreateParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Delete app
         * @param {AppManagementApiMgtAppDeleteAppRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppDeleteApp(requestParameters: AppManagementApiMgtAppDeleteAppRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtAppDeleteApp(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Disable app
         * @param {AppManagementApiMgtAppDisableIdentitySourceRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppDisableIdentitySource(requestParameters: AppManagementApiMgtAppDisableIdentitySourceRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtAppDisableIdentitySource(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Enable app
         * @param {AppManagementApiMgtAppEnableIdentitySourceRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppEnableIdentitySource(requestParameters: AppManagementApiMgtAppEnableIdentitySourceRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtAppEnableIdentitySource(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get app details
         * @param {AppManagementApiMgtAppGetAppRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppGetApp(requestParameters: AppManagementApiMgtAppGetAppRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultAppGetResult> {
            return localVarFp.mgtAppGetApp(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get app configuration
         * @param {AppManagementApiMgtAppGetAppConfigRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppGetAppConfig(requestParameters: AppManagementApiMgtAppGetAppConfigRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultObject> {
            return localVarFp.mgtAppGetAppConfig(requestParameters.appId, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Save app configuration
         * @param {AppManagementApiMgtAppSaveAppConfigRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppSaveAppConfig(requestParameters: AppManagementApiMgtAppSaveAppConfigRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtAppSaveAppConfig(requestParameters.appSaveConfigParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Update app
         * @param {AppManagementApiMgtAppUpdateAppRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppUpdateApp(requestParameters: AppManagementApiMgtAppUpdateAppRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtAppUpdateApp(requestParameters.appUpdateParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get app count
         * @param {AppManagementApiUcAppGetAppCountRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAppGetAppCount(requestParameters: AppManagementApiUcAppGetAppCountRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultString> {
            return localVarFp.ucAppGetAppCount(requestParameters.groupId, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get grouped app list
         * @param {AppManagementApiUcAppGetAppGroupListRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAppGetAppGroupList(requestParameters: AppManagementApiUcAppGetAppGroupListRequest = {}, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultListAppGroupListResult> {
            return localVarFp.ucAppGetAppGroupList(requestParameters.name, requestParameters.appName, requestParameters.code, requestParameters.type, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get app list
         * @param {AppManagementApiUcAppGetAppListRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAppGetAppList(requestParameters: AppManagementApiUcAppGetAppListRequest = {}, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultPageGetAppListResult> {
            return localVarFp.ucAppGetAppList(requestParameters.name, requestParameters.groupId, requestParameters.protocol, requestParameters.loginState, requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for mgtAppCreateApp operation in AppManagementApi.
 */
export interface AppManagementApiMgtAppCreateAppRequest {
    readonly appCreateParam: AppCreateParam
}

/**
 * Request parameters for mgtAppDeleteApp operation in AppManagementApi.
 */
export interface AppManagementApiMgtAppDeleteAppRequest {
    readonly id: string
}

/**
 * Request parameters for mgtAppDisableIdentitySource operation in AppManagementApi.
 */
export interface AppManagementApiMgtAppDisableIdentitySourceRequest {
    readonly id: string
}

/**
 * Request parameters for mgtAppEnableIdentitySource operation in AppManagementApi.
 */
export interface AppManagementApiMgtAppEnableIdentitySourceRequest {
    readonly id: string
}

/**
 * Request parameters for mgtAppGetApp operation in AppManagementApi.
 */
export interface AppManagementApiMgtAppGetAppRequest {
    readonly id: string
}

/**
 * Request parameters for mgtAppGetAppConfig operation in AppManagementApi.
 */
export interface AppManagementApiMgtAppGetAppConfigRequest {
    readonly appId: string
}

/**
 * Request parameters for mgtAppSaveAppConfig operation in AppManagementApi.
 */
export interface AppManagementApiMgtAppSaveAppConfigRequest {
    readonly appSaveConfigParam: AppSaveConfigParam
}

/**
 * Request parameters for mgtAppUpdateApp operation in AppManagementApi.
 */
export interface AppManagementApiMgtAppUpdateAppRequest {
    readonly appUpdateParam: AppUpdateParam
}

/**
 * Request parameters for ucAppGetAppCount operation in AppManagementApi.
 */
export interface AppManagementApiUcAppGetAppCountRequest {
    readonly groupId: string
}

/**
 * Request parameters for ucAppGetAppGroupList operation in AppManagementApi.
 */
export interface AppManagementApiUcAppGetAppGroupListRequest {
    /**
     * Group name
     */
    readonly name?: string

    /**
     * App name
     */
    readonly appName?: string

    /**
     * Group code
     */
    readonly code?: string

    /**
     * Group type
     */
    readonly type?: UcAppGetAppGroupListTypeEnum
}

/**
 * Request parameters for ucAppGetAppList operation in AppManagementApi.
 */
export interface AppManagementApiUcAppGetAppListRequest {
    /**
     * App name
     */
    readonly name?: string

    /**
     * App group ID
     */
    readonly groupId?: string

    /**
     * App protocol
     */
    readonly protocol?: UcAppGetAppListProtocolEnum

    /**
     * Login history filter
     */
    readonly loginState?: UcAppGetAppListLoginStateEnum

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
}

/**
 * AppManagementApi - object-oriented interface
 */
export class AppManagementApi extends BaseAPI {
    /**
     *
     * @summary Create app
     * @param {AppManagementApiMgtAppCreateAppRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAppCreateApp(requestParameters: AppManagementApiMgtAppCreateAppRequest, options?: RawAxiosRequestConfig) {
        return AppManagementApiFp(this.configuration).mgtAppCreateApp(requestParameters.appCreateParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Delete app
     * @param {AppManagementApiMgtAppDeleteAppRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAppDeleteApp(requestParameters: AppManagementApiMgtAppDeleteAppRequest, options?: RawAxiosRequestConfig) {
        return AppManagementApiFp(this.configuration).mgtAppDeleteApp(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Disable app
     * @param {AppManagementApiMgtAppDisableIdentitySourceRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAppDisableIdentitySource(requestParameters: AppManagementApiMgtAppDisableIdentitySourceRequest, options?: RawAxiosRequestConfig) {
        return AppManagementApiFp(this.configuration).mgtAppDisableIdentitySource(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Enable app
     * @param {AppManagementApiMgtAppEnableIdentitySourceRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAppEnableIdentitySource(requestParameters: AppManagementApiMgtAppEnableIdentitySourceRequest, options?: RawAxiosRequestConfig) {
        return AppManagementApiFp(this.configuration).mgtAppEnableIdentitySource(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get app details
     * @param {AppManagementApiMgtAppGetAppRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAppGetApp(requestParameters: AppManagementApiMgtAppGetAppRequest, options?: RawAxiosRequestConfig) {
        return AppManagementApiFp(this.configuration).mgtAppGetApp(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get app configuration
     * @param {AppManagementApiMgtAppGetAppConfigRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAppGetAppConfig(requestParameters: AppManagementApiMgtAppGetAppConfigRequest, options?: RawAxiosRequestConfig) {
        return AppManagementApiFp(this.configuration).mgtAppGetAppConfig(requestParameters.appId, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Save app configuration
     * @param {AppManagementApiMgtAppSaveAppConfigRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAppSaveAppConfig(requestParameters: AppManagementApiMgtAppSaveAppConfigRequest, options?: RawAxiosRequestConfig) {
        return AppManagementApiFp(this.configuration).mgtAppSaveAppConfig(requestParameters.appSaveConfigParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Update app
     * @param {AppManagementApiMgtAppUpdateAppRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAppUpdateApp(requestParameters: AppManagementApiMgtAppUpdateAppRequest, options?: RawAxiosRequestConfig) {
        return AppManagementApiFp(this.configuration).mgtAppUpdateApp(requestParameters.appUpdateParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get app count
     * @param {AppManagementApiUcAppGetAppCountRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public ucAppGetAppCount(requestParameters: AppManagementApiUcAppGetAppCountRequest, options?: RawAxiosRequestConfig) {
        return AppManagementApiFp(this.configuration).ucAppGetAppCount(requestParameters.groupId, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get grouped app list
     * @param {AppManagementApiUcAppGetAppGroupListRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public ucAppGetAppGroupList(requestParameters: AppManagementApiUcAppGetAppGroupListRequest = {}, options?: RawAxiosRequestConfig) {
        return AppManagementApiFp(this.configuration).ucAppGetAppGroupList(requestParameters.name, requestParameters.appName, requestParameters.code, requestParameters.type, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get app list
     * @param {AppManagementApiUcAppGetAppListRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public ucAppGetAppList(requestParameters: AppManagementApiUcAppGetAppListRequest = {}, options?: RawAxiosRequestConfig) {
        return AppManagementApiFp(this.configuration).ucAppGetAppList(requestParameters.name, requestParameters.groupId, requestParameters.protocol, requestParameters.loginState, requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, options).then((request) => request(this.axios, this.basePath));
    }
}

export const UcAppGetAppGroupListTypeEnum = {
    Default: 'default',
    Custom: 'custom',
} as const;
export type UcAppGetAppGroupListTypeEnum = typeof UcAppGetAppGroupListTypeEnum[keyof typeof UcAppGetAppGroupListTypeEnum];
export const UcAppGetAppListProtocolEnum = {
    Oidc: 'OIDC',
    Jwt: 'JWT',
    Form: 'FORM',
    Cas: 'CAS',
    Saml: 'SAML',
} as const;
export type UcAppGetAppListProtocolEnum = typeof UcAppGetAppListProtocolEnum[keyof typeof UcAppGetAppListProtocolEnum];
export const UcAppGetAppListLoginStateEnum = {
    All: 'all',
    LoggedIn: 'logged_in',
    NeverLoggedIn: 'never_logged_in',
} as const;
export type UcAppGetAppListLoginStateEnum = typeof UcAppGetAppListLoginStateEnum[keyof typeof UcAppGetAppListLoginStateEnum];
