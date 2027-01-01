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
import type { ApiRestResultPageIdentitySourceEventRecordListResult } from '../models';
// @ts-ignore
import type { Filter } from '../models';
// @ts-ignore
import type { Sort } from '../models';
/**
 * IdentitySourceEventApi - axios parameter creator
 */
export const IdentitySourceEventApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary Identity source event list
         * @param {string} identitySourceId Identity source ID
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {MgtIdentitySourceEventGetIdentitySourceSynchronizeRecordListActionTypeEnum} [actionType] Action type
         * @param {MgtIdentitySourceEventGetIdentitySourceSynchronizeRecordListObjectTypeEnum} [objectType] Object type
         * @param {MgtIdentitySourceEventGetIdentitySourceSynchronizeRecordListStatusEnum} [status] Event status
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentitySourceEventGetIdentitySourceSynchronizeRecordList: async (identitySourceId: string, current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, actionType?: MgtIdentitySourceEventGetIdentitySourceSynchronizeRecordListActionTypeEnum, objectType?: MgtIdentitySourceEventGetIdentitySourceSynchronizeRecordListObjectTypeEnum, status?: MgtIdentitySourceEventGetIdentitySourceSynchronizeRecordListStatusEnum, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'identitySourceId' is not null or undefined
            assertParamExists('mgtIdentitySourceEventGetIdentitySourceSynchronizeRecordList', 'identitySourceId', identitySourceId)
            const localVarPath = `/apis/brainid.tolim.cn/v1/identity_source/event/record_list`;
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

            if (actionType !== undefined) {
                localVarQueryParameter['actionType'] = actionType;
            }

            if (objectType !== undefined) {
                localVarQueryParameter['objectType'] = objectType;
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
 * IdentitySourceEventApi - functional programming interface
 */
export const IdentitySourceEventApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = IdentitySourceEventApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary Identity source event list
         * @param {string} identitySourceId Identity source ID
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {MgtIdentitySourceEventGetIdentitySourceSynchronizeRecordListActionTypeEnum} [actionType] Action type
         * @param {MgtIdentitySourceEventGetIdentitySourceSynchronizeRecordListObjectTypeEnum} [objectType] Object type
         * @param {MgtIdentitySourceEventGetIdentitySourceSynchronizeRecordListStatusEnum} [status] Event status
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtIdentitySourceEventGetIdentitySourceSynchronizeRecordList(identitySourceId: string, current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, actionType?: MgtIdentitySourceEventGetIdentitySourceSynchronizeRecordListActionTypeEnum, objectType?: MgtIdentitySourceEventGetIdentitySourceSynchronizeRecordListObjectTypeEnum, status?: MgtIdentitySourceEventGetIdentitySourceSynchronizeRecordListStatusEnum, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultPageIdentitySourceEventRecordListResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtIdentitySourceEventGetIdentitySourceSynchronizeRecordList(identitySourceId, current, pageSize, sorts, filters, actionType, objectType, status, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['IdentitySourceEventApi.mgtIdentitySourceEventGetIdentitySourceSynchronizeRecordList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * IdentitySourceEventApi - factory interface
 */
export const IdentitySourceEventApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = IdentitySourceEventApiFp(configuration)
    return {
        /**
         *
         * @summary Identity source event list
         * @param {IdentitySourceEventApiMgtIdentitySourceEventGetIdentitySourceSynchronizeRecordListRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtIdentitySourceEventGetIdentitySourceSynchronizeRecordList(requestParameters: IdentitySourceEventApiMgtIdentitySourceEventGetIdentitySourceSynchronizeRecordListRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultPageIdentitySourceEventRecordListResult> {
            return localVarFp.mgtIdentitySourceEventGetIdentitySourceSynchronizeRecordList(requestParameters.identitySourceId, requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, requestParameters.actionType, requestParameters.objectType, requestParameters.status, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for mgtIdentitySourceEventGetIdentitySourceSynchronizeRecordList operation in IdentitySourceEventApi.
 */
export interface IdentitySourceEventApiMgtIdentitySourceEventGetIdentitySourceSynchronizeRecordListRequest {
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
     * Action type
     */
    readonly actionType?: MgtIdentitySourceEventGetIdentitySourceSynchronizeRecordListActionTypeEnum

    /**
     * Object type
     */
    readonly objectType?: MgtIdentitySourceEventGetIdentitySourceSynchronizeRecordListObjectTypeEnum

    /**
     * Event status
     */
    readonly status?: MgtIdentitySourceEventGetIdentitySourceSynchronizeRecordListStatusEnum
}

/**
 * IdentitySourceEventApi - object-oriented interface
 */
export class IdentitySourceEventApi extends BaseAPI {
    /**
     *
     * @summary Identity source event list
     * @param {IdentitySourceEventApiMgtIdentitySourceEventGetIdentitySourceSynchronizeRecordListRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtIdentitySourceEventGetIdentitySourceSynchronizeRecordList(requestParameters: IdentitySourceEventApiMgtIdentitySourceEventGetIdentitySourceSynchronizeRecordListRequest, options?: RawAxiosRequestConfig) {
        return IdentitySourceEventApiFp(this.configuration).mgtIdentitySourceEventGetIdentitySourceSynchronizeRecordList(requestParameters.identitySourceId, requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, requestParameters.actionType, requestParameters.objectType, requestParameters.status, options).then((request) => request(this.axios, this.basePath));
    }
}

export const MgtIdentitySourceEventGetIdentitySourceSynchronizeRecordListActionTypeEnum = {
    Insert: 'insert',
    Update: 'update',
    Delete: 'delete',
} as const;
export type MgtIdentitySourceEventGetIdentitySourceSynchronizeRecordListActionTypeEnum = typeof MgtIdentitySourceEventGetIdentitySourceSynchronizeRecordListActionTypeEnum[keyof typeof MgtIdentitySourceEventGetIdentitySourceSynchronizeRecordListActionTypeEnum];
export const MgtIdentitySourceEventGetIdentitySourceSynchronizeRecordListObjectTypeEnum = {
    User: 'user',
    Organization: 'organization',
} as const;
export type MgtIdentitySourceEventGetIdentitySourceSynchronizeRecordListObjectTypeEnum = typeof MgtIdentitySourceEventGetIdentitySourceSynchronizeRecordListObjectTypeEnum[keyof typeof MgtIdentitySourceEventGetIdentitySourceSynchronizeRecordListObjectTypeEnum];
export const MgtIdentitySourceEventGetIdentitySourceSynchronizeRecordListStatusEnum = {
    Success: 'success',
    Fail: 'fail',
    Skip: 'skip',
    Pending: 'pending',
} as const;
export type MgtIdentitySourceEventGetIdentitySourceSynchronizeRecordListStatusEnum = typeof MgtIdentitySourceEventGetIdentitySourceSynchronizeRecordListStatusEnum[keyof typeof MgtIdentitySourceEventGetIdentitySourceSynchronizeRecordListStatusEnum];
