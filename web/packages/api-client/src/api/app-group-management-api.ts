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
import type { ApiRestResultAppGroupGetResult } from '../models';
// @ts-ignore
import type { ApiRestResultBoolean } from '../models';
// @ts-ignore
import type { ApiRestResultPageAppGroupListResult } from '../models';
// @ts-ignore
import type { ApiRestResultPageAppListResult } from '../models';
// @ts-ignore
import type { AppGroupCreateParam } from '../models';
// @ts-ignore
import type { AppGroupUpdateParam } from '../models';
// @ts-ignore
import type { Filter } from '../models';
// @ts-ignore
import type { Sort } from '../models';
/**
 * AppGroupManagementApi - axios parameter creator
 */
export const AppGroupManagementApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary Create App group
         * @param {AppGroupCreateParam} appGroupCreateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppGroupCreateAppGroup: async (appGroupCreateParam: AppGroupCreateParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'appGroupCreateParam' is not null or undefined
            assertParamExists('mgtAppGroupCreateAppGroup', 'appGroupCreateParam', appGroupCreateParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/group/create`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(appGroupCreateParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Delete App group
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppGroupDeleteAppGroup: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtAppGroupDeleteAppGroup', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/group/delete/{id}`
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
         * @summary Get app group details
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppGroupGetAppGroup: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtAppGroupGetAppGroup', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/group/get/{id}`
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
         * @summary Get apps in group
         * @param {string} id
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {string} [appName] App name
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppGroupGetAppGroupAssociationList: async (id: string, current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, appName?: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtAppGroupGetAppGroupAssociationList', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/group/{id}/app_list`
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

            if (sorts) {
                localVarQueryParameter['sorts'] = sorts;
            }

            if (filters) {
                localVarQueryParameter['filters'] = filters;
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
         * @summary Get group list
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {string} [name] Group name
         * @param {string} [appName] App name
         * @param {string} [code] Group code
         * @param {MgtAppGroupGetAppGroupListTypeEnum} [type] Group type
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppGroupGetAppGroupList: async (current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, name?: string, appName?: string, code?: string, type?: MgtAppGroupGetAppGroupListTypeEnum, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/group/list`;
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

            if (appName !== undefined) {
                localVarQueryParameter['appName'] = appName;
            }

            if (code !== undefined) {
                localVarQueryParameter['code'] = code;
            }

            if (type !== undefined) {
                localVarQueryParameter['type'] = type;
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
         * @summary Remove app group association
         * @param {string} id
         * @param {Array<string>} appIds App ID list
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppGroupRemoveAssociation: async (id: string, appIds: Array<string>, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtAppGroupRemoveAssociation', 'id', id)
            // verify required parameter 'appIds' is not null or undefined
            assertParamExists('mgtAppGroupRemoveAssociation', 'appIds', appIds)
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/group/remove_association/{id}`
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

            if (appIds) {
                localVarQueryParameter['appIds'] = appIds;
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
         * @summary Update App group
         * @param {AppGroupUpdateParam} appGroupUpdateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppGroupUpdateAppGroup: async (appGroupUpdateParam: AppGroupUpdateParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'appGroupUpdateParam' is not null or undefined
            assertParamExists('mgtAppGroupUpdateAppGroup', 'appGroupUpdateParam', appGroupUpdateParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/group/update`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(appGroupUpdateParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
    }
};

/**
 * AppGroupManagementApi - functional programming interface
 */
export const AppGroupManagementApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = AppGroupManagementApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary Create App group
         * @param {AppGroupCreateParam} appGroupCreateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAppGroupCreateAppGroup(appGroupCreateParam: AppGroupCreateParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAppGroupCreateAppGroup(appGroupCreateParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppGroupManagementApi.mgtAppGroupCreateAppGroup']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Delete App group
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAppGroupDeleteAppGroup(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAppGroupDeleteAppGroup(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppGroupManagementApi.mgtAppGroupDeleteAppGroup']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get app group details
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAppGroupGetAppGroup(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultAppGroupGetResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAppGroupGetAppGroup(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppGroupManagementApi.mgtAppGroupGetAppGroup']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get apps in group
         * @param {string} id
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {string} [appName] App name
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAppGroupGetAppGroupAssociationList(id: string, current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, appName?: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultPageAppListResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAppGroupGetAppGroupAssociationList(id, current, pageSize, sorts, filters, appName, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppGroupManagementApi.mgtAppGroupGetAppGroupAssociationList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get group list
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {string} [name] Group name
         * @param {string} [appName] App name
         * @param {string} [code] Group code
         * @param {MgtAppGroupGetAppGroupListTypeEnum} [type] Group type
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAppGroupGetAppGroupList(current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, name?: string, appName?: string, code?: string, type?: MgtAppGroupGetAppGroupListTypeEnum, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultPageAppGroupListResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAppGroupGetAppGroupList(current, pageSize, sorts, filters, name, appName, code, type, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppGroupManagementApi.mgtAppGroupGetAppGroupList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Remove app group association
         * @param {string} id
         * @param {Array<string>} appIds App ID list
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAppGroupRemoveAssociation(id: string, appIds: Array<string>, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAppGroupRemoveAssociation(id, appIds, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppGroupManagementApi.mgtAppGroupRemoveAssociation']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Update App group
         * @param {AppGroupUpdateParam} appGroupUpdateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAppGroupUpdateAppGroup(appGroupUpdateParam: AppGroupUpdateParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAppGroupUpdateAppGroup(appGroupUpdateParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppGroupManagementApi.mgtAppGroupUpdateAppGroup']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * AppGroupManagementApi - factory interface
 */
export const AppGroupManagementApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = AppGroupManagementApiFp(configuration)
    return {
        /**
         *
         * @summary Create App group
         * @param {AppGroupManagementApiMgtAppGroupCreateAppGroupRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppGroupCreateAppGroup(requestParameters: AppGroupManagementApiMgtAppGroupCreateAppGroupRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtAppGroupCreateAppGroup(requestParameters.appGroupCreateParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Delete App group
         * @param {AppGroupManagementApiMgtAppGroupDeleteAppGroupRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppGroupDeleteAppGroup(requestParameters: AppGroupManagementApiMgtAppGroupDeleteAppGroupRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtAppGroupDeleteAppGroup(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get app group details
         * @param {AppGroupManagementApiMgtAppGroupGetAppGroupRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppGroupGetAppGroup(requestParameters: AppGroupManagementApiMgtAppGroupGetAppGroupRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultAppGroupGetResult> {
            return localVarFp.mgtAppGroupGetAppGroup(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get apps in group
         * @param {AppGroupManagementApiMgtAppGroupGetAppGroupAssociationListRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppGroupGetAppGroupAssociationList(requestParameters: AppGroupManagementApiMgtAppGroupGetAppGroupAssociationListRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultPageAppListResult> {
            return localVarFp.mgtAppGroupGetAppGroupAssociationList(requestParameters.id, requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, requestParameters.appName, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get group list
         * @param {AppGroupManagementApiMgtAppGroupGetAppGroupListRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppGroupGetAppGroupList(requestParameters: AppGroupManagementApiMgtAppGroupGetAppGroupListRequest = {}, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultPageAppGroupListResult> {
            return localVarFp.mgtAppGroupGetAppGroupList(requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, requestParameters.name, requestParameters.appName, requestParameters.code, requestParameters.type, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Remove app group association
         * @param {AppGroupManagementApiMgtAppGroupRemoveAssociationRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppGroupRemoveAssociation(requestParameters: AppGroupManagementApiMgtAppGroupRemoveAssociationRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtAppGroupRemoveAssociation(requestParameters.id, requestParameters.appIds, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Update App group
         * @param {AppGroupManagementApiMgtAppGroupUpdateAppGroupRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppGroupUpdateAppGroup(requestParameters: AppGroupManagementApiMgtAppGroupUpdateAppGroupRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtAppGroupUpdateAppGroup(requestParameters.appGroupUpdateParam, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for mgtAppGroupCreateAppGroup operation in AppGroupManagementApi.
 */
export interface AppGroupManagementApiMgtAppGroupCreateAppGroupRequest {
    readonly appGroupCreateParam: AppGroupCreateParam
}

/**
 * Request parameters for mgtAppGroupDeleteAppGroup operation in AppGroupManagementApi.
 */
export interface AppGroupManagementApiMgtAppGroupDeleteAppGroupRequest {
    readonly id: string
}

/**
 * Request parameters for mgtAppGroupGetAppGroup operation in AppGroupManagementApi.
 */
export interface AppGroupManagementApiMgtAppGroupGetAppGroupRequest {
    readonly id: string
}

/**
 * Request parameters for mgtAppGroupGetAppGroupAssociationList operation in AppGroupManagementApi.
 */
export interface AppGroupManagementApiMgtAppGroupGetAppGroupAssociationListRequest {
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
     * Sort
     */
    readonly sorts?: Array<Sort>

    /**
     * Filter
     */
    readonly filters?: Array<Filter>

    /**
     * App name
     */
    readonly appName?: string
}

/**
 * Request parameters for mgtAppGroupGetAppGroupList operation in AppGroupManagementApi.
 */
export interface AppGroupManagementApiMgtAppGroupGetAppGroupListRequest {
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
    readonly type?: MgtAppGroupGetAppGroupListTypeEnum
}

/**
 * Request parameters for mgtAppGroupRemoveAssociation operation in AppGroupManagementApi.
 */
export interface AppGroupManagementApiMgtAppGroupRemoveAssociationRequest {
    readonly id: string

    /**
     * App ID list
     */
    readonly appIds: Array<string>
}

/**
 * Request parameters for mgtAppGroupUpdateAppGroup operation in AppGroupManagementApi.
 */
export interface AppGroupManagementApiMgtAppGroupUpdateAppGroupRequest {
    readonly appGroupUpdateParam: AppGroupUpdateParam
}

/**
 * AppGroupManagementApi - object-oriented interface
 */
export class AppGroupManagementApi extends BaseAPI {
    /**
     *
     * @summary Create App group
     * @param {AppGroupManagementApiMgtAppGroupCreateAppGroupRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAppGroupCreateAppGroup(requestParameters: AppGroupManagementApiMgtAppGroupCreateAppGroupRequest, options?: RawAxiosRequestConfig) {
        return AppGroupManagementApiFp(this.configuration).mgtAppGroupCreateAppGroup(requestParameters.appGroupCreateParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Delete App group
     * @param {AppGroupManagementApiMgtAppGroupDeleteAppGroupRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAppGroupDeleteAppGroup(requestParameters: AppGroupManagementApiMgtAppGroupDeleteAppGroupRequest, options?: RawAxiosRequestConfig) {
        return AppGroupManagementApiFp(this.configuration).mgtAppGroupDeleteAppGroup(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get app group details
     * @param {AppGroupManagementApiMgtAppGroupGetAppGroupRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAppGroupGetAppGroup(requestParameters: AppGroupManagementApiMgtAppGroupGetAppGroupRequest, options?: RawAxiosRequestConfig) {
        return AppGroupManagementApiFp(this.configuration).mgtAppGroupGetAppGroup(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get apps in group
     * @param {AppGroupManagementApiMgtAppGroupGetAppGroupAssociationListRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAppGroupGetAppGroupAssociationList(requestParameters: AppGroupManagementApiMgtAppGroupGetAppGroupAssociationListRequest, options?: RawAxiosRequestConfig) {
        return AppGroupManagementApiFp(this.configuration).mgtAppGroupGetAppGroupAssociationList(requestParameters.id, requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, requestParameters.appName, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get group list
     * @param {AppGroupManagementApiMgtAppGroupGetAppGroupListRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAppGroupGetAppGroupList(requestParameters: AppGroupManagementApiMgtAppGroupGetAppGroupListRequest = {}, options?: RawAxiosRequestConfig) {
        return AppGroupManagementApiFp(this.configuration).mgtAppGroupGetAppGroupList(requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, requestParameters.name, requestParameters.appName, requestParameters.code, requestParameters.type, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Remove app group association
     * @param {AppGroupManagementApiMgtAppGroupRemoveAssociationRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAppGroupRemoveAssociation(requestParameters: AppGroupManagementApiMgtAppGroupRemoveAssociationRequest, options?: RawAxiosRequestConfig) {
        return AppGroupManagementApiFp(this.configuration).mgtAppGroupRemoveAssociation(requestParameters.id, requestParameters.appIds, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Update App group
     * @param {AppGroupManagementApiMgtAppGroupUpdateAppGroupRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAppGroupUpdateAppGroup(requestParameters: AppGroupManagementApiMgtAppGroupUpdateAppGroupRequest, options?: RawAxiosRequestConfig) {
        return AppGroupManagementApiFp(this.configuration).mgtAppGroupUpdateAppGroup(requestParameters.appGroupUpdateParam, options).then((request) => request(this.axios, this.basePath));
    }
}

export const MgtAppGroupGetAppGroupListTypeEnum = {
    Default: 'default',
    Custom: 'custom',
} as const;
export type MgtAppGroupGetAppGroupListTypeEnum = typeof MgtAppGroupGetAppGroupListTypeEnum[keyof typeof MgtAppGroupGetAppGroupListTypeEnum];
