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
import type { ApiRestResultPageIdentitySourceSyncHistoryListResult } from '../models';
// @ts-ignore
import type { ApiRestResultPageIdentitySourceSyncRecordListResult } from '../models';
// @ts-ignore
import type { ApiRestResultVoid } from '../models';
// @ts-ignore
import type { Filter } from '../models';
// @ts-ignore
import type { Sort } from '../models';
/**
 * IdentitySourceSynchronizationApi - axios parameter creator
 */
export const IdentitySourceSynchronizationApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary Execute Identity source synchronization
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentitySourceSyncExecuteIdentitySourceSync: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtIdentitySourceSyncExecuteIdentitySourceSync', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/identity_source/sync/execute/{id}`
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
         * @summary Sync history list
         * @param {string} identitySourceId Identity source ID
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {MgtIdentitySourceSyncGetIdentitySourceSyncHistoryListObjectTypeEnum} [objectType] Object type
         * @param {MgtIdentitySourceSyncGetIdentitySourceSyncHistoryListTriggerTypeEnum} [triggerType] Trigger type
         * @param {MgtIdentitySourceSyncGetIdentitySourceSyncHistoryListStatusEnum} [status] Trigger type
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentitySourceSyncGetIdentitySourceSyncHistoryList: async (identitySourceId: string, current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, objectType?: MgtIdentitySourceSyncGetIdentitySourceSyncHistoryListObjectTypeEnum, triggerType?: MgtIdentitySourceSyncGetIdentitySourceSyncHistoryListTriggerTypeEnum, status?: MgtIdentitySourceSyncGetIdentitySourceSyncHistoryListStatusEnum, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'identitySourceId' is not null or undefined
            assertParamExists('mgtIdentitySourceSyncGetIdentitySourceSyncHistoryList', 'identitySourceId', identitySourceId)
            const localVarPath = `/apis/brainid.tolim.cn/v1/identity_source/sync/history_list`;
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

            if (identitySourceId !== undefined) {
                localVarQueryParameter['identitySourceId'] = identitySourceId;
            }

            if (objectType !== undefined) {
                localVarQueryParameter['objectType'] = objectType;
            }

            if (triggerType !== undefined) {
                localVarQueryParameter['triggerType'] = triggerType;
            }

            if (status !== undefined) {
                localVarQueryParameter['status'] = status;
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
         * @summary Sync record list
         * @param {string} syncHistoryId History record ID
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {MgtIdentitySourceSyncGetIdentitySourceSyncRecordListObjectTypeEnum} [objectType] Object type
         * @param {MgtIdentitySourceSyncGetIdentitySourceSyncRecordListActionTypeEnum} [actionType] Action type
         * @param {MgtIdentitySourceSyncGetIdentitySourceSyncRecordListStatusEnum} [status] Status
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentitySourceSyncGetIdentitySourceSyncRecordList: async (syncHistoryId: string, current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, objectType?: MgtIdentitySourceSyncGetIdentitySourceSyncRecordListObjectTypeEnum, actionType?: MgtIdentitySourceSyncGetIdentitySourceSyncRecordListActionTypeEnum, status?: MgtIdentitySourceSyncGetIdentitySourceSyncRecordListStatusEnum, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'syncHistoryId' is not null or undefined
            assertParamExists('mgtIdentitySourceSyncGetIdentitySourceSyncRecordList', 'syncHistoryId', syncHistoryId)
            const localVarPath = `/apis/brainid.tolim.cn/v1/identity_source/sync/record_list`;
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

            if (syncHistoryId !== undefined) {
                localVarQueryParameter['syncHistoryId'] = syncHistoryId;
            }

            if (objectType !== undefined) {
                localVarQueryParameter['objectType'] = objectType;
            }

            if (actionType !== undefined) {
                localVarQueryParameter['actionType'] = actionType;
            }

            if (status !== undefined) {
                localVarQueryParameter['status'] = status;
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
 * IdentitySourceSynchronizationApi - functional programming interface
 */
export const IdentitySourceSynchronizationApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = IdentitySourceSynchronizationApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary Execute Identity source synchronization
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtIdentitySourceSyncExecuteIdentitySourceSync(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultVoid>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtIdentitySourceSyncExecuteIdentitySourceSync(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['IdentitySourceSynchronizationApi.mgtIdentitySourceSyncExecuteIdentitySourceSync']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Sync history list
         * @param {string} identitySourceId Identity source ID
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {MgtIdentitySourceSyncGetIdentitySourceSyncHistoryListObjectTypeEnum} [objectType] Object type
         * @param {MgtIdentitySourceSyncGetIdentitySourceSyncHistoryListTriggerTypeEnum} [triggerType] Trigger type
         * @param {MgtIdentitySourceSyncGetIdentitySourceSyncHistoryListStatusEnum} [status] Trigger type
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtIdentitySourceSyncGetIdentitySourceSyncHistoryList(identitySourceId: string, current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, objectType?: MgtIdentitySourceSyncGetIdentitySourceSyncHistoryListObjectTypeEnum, triggerType?: MgtIdentitySourceSyncGetIdentitySourceSyncHistoryListTriggerTypeEnum, status?: MgtIdentitySourceSyncGetIdentitySourceSyncHistoryListStatusEnum, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultPageIdentitySourceSyncHistoryListResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtIdentitySourceSyncGetIdentitySourceSyncHistoryList(identitySourceId, current, pageSize, sorts, filters, objectType, triggerType, status, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['IdentitySourceSynchronizationApi.mgtIdentitySourceSyncGetIdentitySourceSyncHistoryList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Sync record list
         * @param {string} syncHistoryId History record ID
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {MgtIdentitySourceSyncGetIdentitySourceSyncRecordListObjectTypeEnum} [objectType] Object type
         * @param {MgtIdentitySourceSyncGetIdentitySourceSyncRecordListActionTypeEnum} [actionType] Action type
         * @param {MgtIdentitySourceSyncGetIdentitySourceSyncRecordListStatusEnum} [status] Status
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtIdentitySourceSyncGetIdentitySourceSyncRecordList(syncHistoryId: string, current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, objectType?: MgtIdentitySourceSyncGetIdentitySourceSyncRecordListObjectTypeEnum, actionType?: MgtIdentitySourceSyncGetIdentitySourceSyncRecordListActionTypeEnum, status?: MgtIdentitySourceSyncGetIdentitySourceSyncRecordListStatusEnum, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultPageIdentitySourceSyncRecordListResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtIdentitySourceSyncGetIdentitySourceSyncRecordList(syncHistoryId, current, pageSize, sorts, filters, objectType, actionType, status, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['IdentitySourceSynchronizationApi.mgtIdentitySourceSyncGetIdentitySourceSyncRecordList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * IdentitySourceSynchronizationApi - factory interface
 */
export const IdentitySourceSynchronizationApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = IdentitySourceSynchronizationApiFp(configuration)
    return {
        /**
         *
         * @summary Execute Identity source synchronization
         * @param {IdentitySourceSynchronizationApiMgtIdentitySourceSyncExecuteIdentitySourceSyncRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentitySourceSyncExecuteIdentitySourceSync(requestParameters: IdentitySourceSynchronizationApiMgtIdentitySourceSyncExecuteIdentitySourceSyncRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultVoid> {
            return localVarFp.mgtIdentitySourceSyncExecuteIdentitySourceSync(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Sync history list
         * @param {IdentitySourceSynchronizationApiMgtIdentitySourceSyncGetIdentitySourceSyncHistoryListRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentitySourceSyncGetIdentitySourceSyncHistoryList(requestParameters: IdentitySourceSynchronizationApiMgtIdentitySourceSyncGetIdentitySourceSyncHistoryListRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultPageIdentitySourceSyncHistoryListResult> {
            return localVarFp.mgtIdentitySourceSyncGetIdentitySourceSyncHistoryList(requestParameters.identitySourceId, requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, requestParameters.objectType, requestParameters.triggerType, requestParameters.status, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Sync record list
         * @param {IdentitySourceSynchronizationApiMgtIdentitySourceSyncGetIdentitySourceSyncRecordListRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentitySourceSyncGetIdentitySourceSyncRecordList(requestParameters: IdentitySourceSynchronizationApiMgtIdentitySourceSyncGetIdentitySourceSyncRecordListRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultPageIdentitySourceSyncRecordListResult> {
            return localVarFp.mgtIdentitySourceSyncGetIdentitySourceSyncRecordList(requestParameters.syncHistoryId, requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, requestParameters.objectType, requestParameters.actionType, requestParameters.status, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for mgtIdentitySourceSyncExecuteIdentitySourceSync operation in IdentitySourceSynchronizationApi.
 */
export interface IdentitySourceSynchronizationApiMgtIdentitySourceSyncExecuteIdentitySourceSyncRequest {
    readonly id: string
}

/**
 * Request parameters for mgtIdentitySourceSyncGetIdentitySourceSyncHistoryList operation in IdentitySourceSynchronizationApi.
 */
export interface IdentitySourceSynchronizationApiMgtIdentitySourceSyncGetIdentitySourceSyncHistoryListRequest {
    /**
     * Identity source ID
     */
    readonly identitySourceId: string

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
     * Object type
     */
    readonly objectType?: MgtIdentitySourceSyncGetIdentitySourceSyncHistoryListObjectTypeEnum

    /**
     * Trigger type
     */
    readonly triggerType?: MgtIdentitySourceSyncGetIdentitySourceSyncHistoryListTriggerTypeEnum

    /**
     * Trigger type
     */
    readonly status?: MgtIdentitySourceSyncGetIdentitySourceSyncHistoryListStatusEnum
}

/**
 * Request parameters for mgtIdentitySourceSyncGetIdentitySourceSyncRecordList operation in IdentitySourceSynchronizationApi.
 */
export interface IdentitySourceSynchronizationApiMgtIdentitySourceSyncGetIdentitySourceSyncRecordListRequest {
    /**
     * History record ID
     */
    readonly syncHistoryId: string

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
     * Object type
     */
    readonly objectType?: MgtIdentitySourceSyncGetIdentitySourceSyncRecordListObjectTypeEnum

    /**
     * Action type
     */
    readonly actionType?: MgtIdentitySourceSyncGetIdentitySourceSyncRecordListActionTypeEnum

    /**
     * Status
     */
    readonly status?: MgtIdentitySourceSyncGetIdentitySourceSyncRecordListStatusEnum
}

/**
 * IdentitySourceSynchronizationApi - object-oriented interface
 */
export class IdentitySourceSynchronizationApi extends BaseAPI {
    /**
     *
     * @summary Execute Identity source synchronization
     * @param {IdentitySourceSynchronizationApiMgtIdentitySourceSyncExecuteIdentitySourceSyncRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtIdentitySourceSyncExecuteIdentitySourceSync(requestParameters: IdentitySourceSynchronizationApiMgtIdentitySourceSyncExecuteIdentitySourceSyncRequest, options?: RawAxiosRequestConfig) {
        return IdentitySourceSynchronizationApiFp(this.configuration).mgtIdentitySourceSyncExecuteIdentitySourceSync(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Sync history list
     * @param {IdentitySourceSynchronizationApiMgtIdentitySourceSyncGetIdentitySourceSyncHistoryListRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtIdentitySourceSyncGetIdentitySourceSyncHistoryList(requestParameters: IdentitySourceSynchronizationApiMgtIdentitySourceSyncGetIdentitySourceSyncHistoryListRequest, options?: RawAxiosRequestConfig) {
        return IdentitySourceSynchronizationApiFp(this.configuration).mgtIdentitySourceSyncGetIdentitySourceSyncHistoryList(requestParameters.identitySourceId, requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, requestParameters.objectType, requestParameters.triggerType, requestParameters.status, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Sync record list
     * @param {IdentitySourceSynchronizationApiMgtIdentitySourceSyncGetIdentitySourceSyncRecordListRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtIdentitySourceSyncGetIdentitySourceSyncRecordList(requestParameters: IdentitySourceSynchronizationApiMgtIdentitySourceSyncGetIdentitySourceSyncRecordListRequest, options?: RawAxiosRequestConfig) {
        return IdentitySourceSynchronizationApiFp(this.configuration).mgtIdentitySourceSyncGetIdentitySourceSyncRecordList(requestParameters.syncHistoryId, requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, requestParameters.objectType, requestParameters.actionType, requestParameters.status, options).then((request) => request(this.axios, this.basePath));
    }
}

export const MgtIdentitySourceSyncGetIdentitySourceSyncHistoryListObjectTypeEnum = {
    User: 'user',
    Organization: 'organization',
} as const;
export type MgtIdentitySourceSyncGetIdentitySourceSyncHistoryListObjectTypeEnum = typeof MgtIdentitySourceSyncGetIdentitySourceSyncHistoryListObjectTypeEnum[keyof typeof MgtIdentitySourceSyncGetIdentitySourceSyncHistoryListObjectTypeEnum];
export const MgtIdentitySourceSyncGetIdentitySourceSyncHistoryListTriggerTypeEnum = {
    Manual: 'manual',
    Job: 'job',
} as const;
export type MgtIdentitySourceSyncGetIdentitySourceSyncHistoryListTriggerTypeEnum = typeof MgtIdentitySourceSyncGetIdentitySourceSyncHistoryListTriggerTypeEnum[keyof typeof MgtIdentitySourceSyncGetIdentitySourceSyncHistoryListTriggerTypeEnum];
export const MgtIdentitySourceSyncGetIdentitySourceSyncHistoryListStatusEnum = {
    Success: 'success',
    Fail: 'fail',
    Skip: 'skip',
    Pending: 'pending',
} as const;
export type MgtIdentitySourceSyncGetIdentitySourceSyncHistoryListStatusEnum = typeof MgtIdentitySourceSyncGetIdentitySourceSyncHistoryListStatusEnum[keyof typeof MgtIdentitySourceSyncGetIdentitySourceSyncHistoryListStatusEnum];
export const MgtIdentitySourceSyncGetIdentitySourceSyncRecordListObjectTypeEnum = {
    User: 'user',
    Organization: 'organization',
} as const;
export type MgtIdentitySourceSyncGetIdentitySourceSyncRecordListObjectTypeEnum = typeof MgtIdentitySourceSyncGetIdentitySourceSyncRecordListObjectTypeEnum[keyof typeof MgtIdentitySourceSyncGetIdentitySourceSyncRecordListObjectTypeEnum];
export const MgtIdentitySourceSyncGetIdentitySourceSyncRecordListActionTypeEnum = {
    Insert: 'insert',
    Update: 'update',
    Delete: 'delete',
} as const;
export type MgtIdentitySourceSyncGetIdentitySourceSyncRecordListActionTypeEnum = typeof MgtIdentitySourceSyncGetIdentitySourceSyncRecordListActionTypeEnum[keyof typeof MgtIdentitySourceSyncGetIdentitySourceSyncRecordListActionTypeEnum];
export const MgtIdentitySourceSyncGetIdentitySourceSyncRecordListStatusEnum = {
    Success: 'success',
    Fail: 'fail',
    Skip: 'skip',
    Pending: 'pending',
} as const;
export type MgtIdentitySourceSyncGetIdentitySourceSyncRecordListStatusEnum = typeof MgtIdentitySourceSyncGetIdentitySourceSyncRecordListStatusEnum[keyof typeof MgtIdentitySourceSyncGetIdentitySourceSyncRecordListStatusEnum];
