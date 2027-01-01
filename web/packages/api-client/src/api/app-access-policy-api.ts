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
import type { ApiRestResultPageAppAccessPolicyResult } from '../models';
// @ts-ignore
import type { AppAccessPolicyCreateParam } from '../models';
// @ts-ignore
import type { Filter } from '../models';
// @ts-ignore
import type { Sort } from '../models';
/**
 * AppAccessPolicyApi - axios parameter creator
 */
export const AppAccessPolicyApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary Create app access policy
         * @param {AppAccessPolicyCreateParam} appAccessPolicyCreateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppAccessPolicyCreateAppAccessPolicy: async (appAccessPolicyCreateParam: AppAccessPolicyCreateParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'appAccessPolicyCreateParam' is not null or undefined
            assertParamExists('mgtAppAccessPolicyCreateAppAccessPolicy', 'appAccessPolicyCreateParam', appAccessPolicyCreateParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/access_policy/create`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(appAccessPolicyCreateParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Cancel app access policy
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppAccessPolicyDeleteAppAccessPolicy: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtAppAccessPolicyDeleteAppAccessPolicy', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/access_policy/delete/{id}`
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
         * @summary Disable app access policy
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppAccessPolicyDisableAppAccessPolicy: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtAppAccessPolicyDisableAppAccessPolicy', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/access_policy/disable/{id}`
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
         * @summary Enable app access policy
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppAccessPolicyEnableAppAccessPolicy: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtAppAccessPolicyEnableAppAccessPolicy', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/access_policy/enable/{id}`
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
         * @summary Get app access policy list
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {string} [appId] App ID
         * @param {string} [subjectName] Subject name
         * @param {string} [subjectId] Subject ID
         * @param {MgtAppAccessPolicyGetAppAccessPolicyListSubjectTypeEnum} [subjectType] Subject type
         * @param {string} [appName] App name
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppAccessPolicyGetAppAccessPolicyList: async (current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, appId?: string, subjectName?: string, subjectId?: string, subjectType?: MgtAppAccessPolicyGetAppAccessPolicyListSubjectTypeEnum, appName?: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/access_policy/list`;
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

            if (subjectName !== undefined) {
                localVarQueryParameter['subjectName'] = subjectName;
            }

            if (subjectId !== undefined) {
                localVarQueryParameter['subjectId'] = subjectId;
            }

            if (subjectType !== undefined) {
                localVarQueryParameter['subjectType'] = subjectType;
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
    }
};

/**
 * AppAccessPolicyApi - functional programming interface
 */
export const AppAccessPolicyApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = AppAccessPolicyApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary Create app access policy
         * @param {AppAccessPolicyCreateParam} appAccessPolicyCreateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAppAccessPolicyCreateAppAccessPolicy(appAccessPolicyCreateParam: AppAccessPolicyCreateParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAppAccessPolicyCreateAppAccessPolicy(appAccessPolicyCreateParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppAccessPolicyApi.mgtAppAccessPolicyCreateAppAccessPolicy']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Cancel app access policy
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAppAccessPolicyDeleteAppAccessPolicy(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAppAccessPolicyDeleteAppAccessPolicy(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppAccessPolicyApi.mgtAppAccessPolicyDeleteAppAccessPolicy']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Disable app access policy
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAppAccessPolicyDisableAppAccessPolicy(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAppAccessPolicyDisableAppAccessPolicy(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppAccessPolicyApi.mgtAppAccessPolicyDisableAppAccessPolicy']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Enable app access policy
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAppAccessPolicyEnableAppAccessPolicy(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAppAccessPolicyEnableAppAccessPolicy(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppAccessPolicyApi.mgtAppAccessPolicyEnableAppAccessPolicy']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get app access policy list
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {string} [appId] App ID
         * @param {string} [subjectName] Subject name
         * @param {string} [subjectId] Subject ID
         * @param {MgtAppAccessPolicyGetAppAccessPolicyListSubjectTypeEnum} [subjectType] Subject type
         * @param {string} [appName] App name
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAppAccessPolicyGetAppAccessPolicyList(current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, appId?: string, subjectName?: string, subjectId?: string, subjectType?: MgtAppAccessPolicyGetAppAccessPolicyListSubjectTypeEnum, appName?: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultPageAppAccessPolicyResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAppAccessPolicyGetAppAccessPolicyList(current, pageSize, sorts, filters, appId, subjectName, subjectId, subjectType, appName, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppAccessPolicyApi.mgtAppAccessPolicyGetAppAccessPolicyList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * AppAccessPolicyApi - factory interface
 */
export const AppAccessPolicyApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = AppAccessPolicyApiFp(configuration)
    return {
        /**
         *
         * @summary Create app access policy
         * @param {AppAccessPolicyApiMgtAppAccessPolicyCreateAppAccessPolicyRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppAccessPolicyCreateAppAccessPolicy(requestParameters: AppAccessPolicyApiMgtAppAccessPolicyCreateAppAccessPolicyRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtAppAccessPolicyCreateAppAccessPolicy(requestParameters.appAccessPolicyCreateParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Cancel app access policy
         * @param {AppAccessPolicyApiMgtAppAccessPolicyDeleteAppAccessPolicyRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppAccessPolicyDeleteAppAccessPolicy(requestParameters: AppAccessPolicyApiMgtAppAccessPolicyDeleteAppAccessPolicyRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtAppAccessPolicyDeleteAppAccessPolicy(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Disable app access policy
         * @param {AppAccessPolicyApiMgtAppAccessPolicyDisableAppAccessPolicyRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppAccessPolicyDisableAppAccessPolicy(requestParameters: AppAccessPolicyApiMgtAppAccessPolicyDisableAppAccessPolicyRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtAppAccessPolicyDisableAppAccessPolicy(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Enable app access policy
         * @param {AppAccessPolicyApiMgtAppAccessPolicyEnableAppAccessPolicyRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppAccessPolicyEnableAppAccessPolicy(requestParameters: AppAccessPolicyApiMgtAppAccessPolicyEnableAppAccessPolicyRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtAppAccessPolicyEnableAppAccessPolicy(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get app access policy list
         * @param {AppAccessPolicyApiMgtAppAccessPolicyGetAppAccessPolicyListRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppAccessPolicyGetAppAccessPolicyList(requestParameters: AppAccessPolicyApiMgtAppAccessPolicyGetAppAccessPolicyListRequest = {}, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultPageAppAccessPolicyResult> {
            return localVarFp.mgtAppAccessPolicyGetAppAccessPolicyList(requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, requestParameters.appId, requestParameters.subjectName, requestParameters.subjectId, requestParameters.subjectType, requestParameters.appName, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for mgtAppAccessPolicyCreateAppAccessPolicy operation in AppAccessPolicyApi.
 */
export interface AppAccessPolicyApiMgtAppAccessPolicyCreateAppAccessPolicyRequest {
    readonly appAccessPolicyCreateParam: AppAccessPolicyCreateParam
}

/**
 * Request parameters for mgtAppAccessPolicyDeleteAppAccessPolicy operation in AppAccessPolicyApi.
 */
export interface AppAccessPolicyApiMgtAppAccessPolicyDeleteAppAccessPolicyRequest {
    readonly id: string
}

/**
 * Request parameters for mgtAppAccessPolicyDisableAppAccessPolicy operation in AppAccessPolicyApi.
 */
export interface AppAccessPolicyApiMgtAppAccessPolicyDisableAppAccessPolicyRequest {
    readonly id: string
}

/**
 * Request parameters for mgtAppAccessPolicyEnableAppAccessPolicy operation in AppAccessPolicyApi.
 */
export interface AppAccessPolicyApiMgtAppAccessPolicyEnableAppAccessPolicyRequest {
    readonly id: string
}

/**
 * Request parameters for mgtAppAccessPolicyGetAppAccessPolicyList operation in AppAccessPolicyApi.
 */
export interface AppAccessPolicyApiMgtAppAccessPolicyGetAppAccessPolicyListRequest {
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
     * App ID
     */
    readonly appId?: string

    /**
     * Subject name
     */
    readonly subjectName?: string

    /**
     * Subject ID
     */
    readonly subjectId?: string

    /**
     * Subject type
     */
    readonly subjectType?: MgtAppAccessPolicyGetAppAccessPolicyListSubjectTypeEnum

    /**
     * App name
     */
    readonly appName?: string
}

/**
 * AppAccessPolicyApi - object-oriented interface
 */
export class AppAccessPolicyApi extends BaseAPI {
    /**
     *
     * @summary Create app access policy
     * @param {AppAccessPolicyApiMgtAppAccessPolicyCreateAppAccessPolicyRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAppAccessPolicyCreateAppAccessPolicy(requestParameters: AppAccessPolicyApiMgtAppAccessPolicyCreateAppAccessPolicyRequest, options?: RawAxiosRequestConfig) {
        return AppAccessPolicyApiFp(this.configuration).mgtAppAccessPolicyCreateAppAccessPolicy(requestParameters.appAccessPolicyCreateParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Cancel app access policy
     * @param {AppAccessPolicyApiMgtAppAccessPolicyDeleteAppAccessPolicyRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAppAccessPolicyDeleteAppAccessPolicy(requestParameters: AppAccessPolicyApiMgtAppAccessPolicyDeleteAppAccessPolicyRequest, options?: RawAxiosRequestConfig) {
        return AppAccessPolicyApiFp(this.configuration).mgtAppAccessPolicyDeleteAppAccessPolicy(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Disable app access policy
     * @param {AppAccessPolicyApiMgtAppAccessPolicyDisableAppAccessPolicyRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAppAccessPolicyDisableAppAccessPolicy(requestParameters: AppAccessPolicyApiMgtAppAccessPolicyDisableAppAccessPolicyRequest, options?: RawAxiosRequestConfig) {
        return AppAccessPolicyApiFp(this.configuration).mgtAppAccessPolicyDisableAppAccessPolicy(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Enable app access policy
     * @param {AppAccessPolicyApiMgtAppAccessPolicyEnableAppAccessPolicyRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAppAccessPolicyEnableAppAccessPolicy(requestParameters: AppAccessPolicyApiMgtAppAccessPolicyEnableAppAccessPolicyRequest, options?: RawAxiosRequestConfig) {
        return AppAccessPolicyApiFp(this.configuration).mgtAppAccessPolicyEnableAppAccessPolicy(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get app access policy list
     * @param {AppAccessPolicyApiMgtAppAccessPolicyGetAppAccessPolicyListRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAppAccessPolicyGetAppAccessPolicyList(requestParameters: AppAccessPolicyApiMgtAppAccessPolicyGetAppAccessPolicyListRequest = {}, options?: RawAxiosRequestConfig) {
        return AppAccessPolicyApiFp(this.configuration).mgtAppAccessPolicyGetAppAccessPolicyList(requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, requestParameters.appId, requestParameters.subjectName, requestParameters.subjectId, requestParameters.subjectType, requestParameters.appName, options).then((request) => request(this.axios, this.basePath));
    }
}

export const MgtAppAccessPolicyGetAppAccessPolicyListSubjectTypeEnum = {
    Role: 'ROLE',
    User: 'USER',
    Organization: 'ORGANIZATION',
    UserGroup: 'USER_GROUP',
    Client: 'CLIENT',
    Position: 'POSITION',
} as const;
export type MgtAppAccessPolicyGetAppAccessPolicyListSubjectTypeEnum = typeof MgtAppAccessPolicyGetAppAccessPolicyListSubjectTypeEnum[keyof typeof MgtAppAccessPolicyGetAppAccessPolicyListSubjectTypeEnum];
