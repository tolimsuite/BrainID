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
import type { ApiRestResultAppAccessRequestResult } from '../models';
// @ts-ignore
import type { ApiRestResultBoolean } from '../models';
// @ts-ignore
import type { ApiRestResultPageAppAccessRequestResult } from '../models';
// @ts-ignore
import type { AppAccessRequestCreateParam } from '../models';
// @ts-ignore
import type { AppAccessRequestReviewParam } from '../models';
// @ts-ignore
import type { Filter } from '../models';
// @ts-ignore
import type { Sort } from '../models';
/**
 * AppAccessRequestApi - axios parameter creator
 */
export const AppAccessRequestApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary Approve app access request
         * @param {AppAccessRequestReviewParam} appAccessRequestReviewParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppAccessRequestApproveAppAccessRequest: async (appAccessRequestReviewParam: AppAccessRequestReviewParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'appAccessRequestReviewParam' is not null or undefined
            assertParamExists('mgtAppAccessRequestApproveAppAccessRequest', 'appAccessRequestReviewParam', appAccessRequestReviewParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/access_request/approve`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(appAccessRequestReviewParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Get app access request list
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {MgtAppAccessRequestGetAppAccessRequestListStatusEnum} [status] Status
         * @param {string} [appName] App name
         * @param {string} [username] Username
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppAccessRequestGetAppAccessRequestList: async (current?: number, pageSize?: number, status?: MgtAppAccessRequestGetAppAccessRequestListStatusEnum, appName?: string, username?: string, sorts?: Array<Sort>, filters?: Array<Filter>, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/access_request/list`;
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

            if (status !== undefined) {
                localVarQueryParameter['status'] = status;
            }

            if (appName !== undefined) {
                localVarQueryParameter['appName'] = appName;
            }

            if (username !== undefined) {
                localVarQueryParameter['username'] = username;
            }

            if (sorts) {
                localVarQueryParameter['sorts'] = sorts;
            }

            if (filters) {
                localVarQueryParameter['filters'] = filters;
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
         * @summary Reject app access request
         * @param {AppAccessRequestReviewParam} appAccessRequestReviewParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppAccessRequestRejectAppAccessRequest: async (appAccessRequestReviewParam: AppAccessRequestReviewParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'appAccessRequestReviewParam' is not null or undefined
            assertParamExists('mgtAppAccessRequestRejectAppAccessRequest', 'appAccessRequestReviewParam', appAccessRequestReviewParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/access_request/reject`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(appAccessRequestReviewParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Cancel app access request
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAppAccessRequestCancelAppAccessRequest: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('ucAppAccessRequestCancelAppAccessRequest', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/access_request/cancel/{id}`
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
         * @summary Create app access request
         * @param {AppAccessRequestCreateParam} appAccessRequestCreateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAppAccessRequestCreateAppAccessRequest: async (appAccessRequestCreateParam: AppAccessRequestCreateParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'appAccessRequestCreateParam' is not null or undefined
            assertParamExists('ucAppAccessRequestCreateAppAccessRequest', 'appAccessRequestCreateParam', appAccessRequestCreateParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/access_request/create`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(appAccessRequestCreateParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Get my app access request list
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {UcAppAccessRequestGetMyAccessRequestListStatusEnum} [status] Status
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAppAccessRequestGetMyAccessRequestList: async (current?: number, pageSize?: number, status?: UcAppAccessRequestGetMyAccessRequestListStatusEnum, sorts?: Array<Sort>, filters?: Array<Filter>, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/access_request/my_list`;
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

            if (status !== undefined) {
                localVarQueryParameter['status'] = status;
            }

            if (sorts) {
                localVarQueryParameter['sorts'] = sorts;
            }

            if (filters) {
                localVarQueryParameter['filters'] = filters;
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
 * AppAccessRequestApi - functional programming interface
 */
export const AppAccessRequestApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = AppAccessRequestApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary Approve app access request
         * @param {AppAccessRequestReviewParam} appAccessRequestReviewParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAppAccessRequestApproveAppAccessRequest(appAccessRequestReviewParam: AppAccessRequestReviewParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAppAccessRequestApproveAppAccessRequest(appAccessRequestReviewParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppAccessRequestApi.mgtAppAccessRequestApproveAppAccessRequest']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get app access request list
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {MgtAppAccessRequestGetAppAccessRequestListStatusEnum} [status] Status
         * @param {string} [appName] App name
         * @param {string} [username] Username
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAppAccessRequestGetAppAccessRequestList(current?: number, pageSize?: number, status?: MgtAppAccessRequestGetAppAccessRequestListStatusEnum, appName?: string, username?: string, sorts?: Array<Sort>, filters?: Array<Filter>, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultPageAppAccessRequestResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAppAccessRequestGetAppAccessRequestList(current, pageSize, status, appName, username, sorts, filters, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppAccessRequestApi.mgtAppAccessRequestGetAppAccessRequestList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Reject app access request
         * @param {AppAccessRequestReviewParam} appAccessRequestReviewParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAppAccessRequestRejectAppAccessRequest(appAccessRequestReviewParam: AppAccessRequestReviewParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAppAccessRequestRejectAppAccessRequest(appAccessRequestReviewParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppAccessRequestApi.mgtAppAccessRequestRejectAppAccessRequest']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Cancel app access request
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async ucAppAccessRequestCancelAppAccessRequest(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.ucAppAccessRequestCancelAppAccessRequest(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppAccessRequestApi.ucAppAccessRequestCancelAppAccessRequest']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Create app access request
         * @param {AppAccessRequestCreateParam} appAccessRequestCreateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async ucAppAccessRequestCreateAppAccessRequest(appAccessRequestCreateParam: AppAccessRequestCreateParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultAppAccessRequestResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.ucAppAccessRequestCreateAppAccessRequest(appAccessRequestCreateParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppAccessRequestApi.ucAppAccessRequestCreateAppAccessRequest']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get my app access request list
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {UcAppAccessRequestGetMyAccessRequestListStatusEnum} [status] Status
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async ucAppAccessRequestGetMyAccessRequestList(current?: number, pageSize?: number, status?: UcAppAccessRequestGetMyAccessRequestListStatusEnum, sorts?: Array<Sort>, filters?: Array<Filter>, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultPageAppAccessRequestResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.ucAppAccessRequestGetMyAccessRequestList(current, pageSize, status, sorts, filters, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppAccessRequestApi.ucAppAccessRequestGetMyAccessRequestList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * AppAccessRequestApi - factory interface
 */
export const AppAccessRequestApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = AppAccessRequestApiFp(configuration)
    return {
        /**
         *
         * @summary Approve app access request
         * @param {AppAccessRequestApiMgtAppAccessRequestApproveAppAccessRequestRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppAccessRequestApproveAppAccessRequest(requestParameters: AppAccessRequestApiMgtAppAccessRequestApproveAppAccessRequestRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtAppAccessRequestApproveAppAccessRequest(requestParameters.appAccessRequestReviewParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get app access request list
         * @param {AppAccessRequestApiMgtAppAccessRequestGetAppAccessRequestListRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppAccessRequestGetAppAccessRequestList(requestParameters: AppAccessRequestApiMgtAppAccessRequestGetAppAccessRequestListRequest = {}, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultPageAppAccessRequestResult> {
            return localVarFp.mgtAppAccessRequestGetAppAccessRequestList(requestParameters.current, requestParameters.pageSize, requestParameters.status, requestParameters.appName, requestParameters.username, requestParameters.sorts, requestParameters.filters, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Reject app access request
         * @param {AppAccessRequestApiMgtAppAccessRequestRejectAppAccessRequestRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppAccessRequestRejectAppAccessRequest(requestParameters: AppAccessRequestApiMgtAppAccessRequestRejectAppAccessRequestRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtAppAccessRequestRejectAppAccessRequest(requestParameters.appAccessRequestReviewParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Cancel app access request
         * @param {AppAccessRequestApiUcAppAccessRequestCancelAppAccessRequestRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAppAccessRequestCancelAppAccessRequest(requestParameters: AppAccessRequestApiUcAppAccessRequestCancelAppAccessRequestRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.ucAppAccessRequestCancelAppAccessRequest(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Create app access request
         * @param {AppAccessRequestApiUcAppAccessRequestCreateAppAccessRequestRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAppAccessRequestCreateAppAccessRequest(requestParameters: AppAccessRequestApiUcAppAccessRequestCreateAppAccessRequestRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultAppAccessRequestResult> {
            return localVarFp.ucAppAccessRequestCreateAppAccessRequest(requestParameters.appAccessRequestCreateParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get my app access request list
         * @param {AppAccessRequestApiUcAppAccessRequestGetMyAccessRequestListRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAppAccessRequestGetMyAccessRequestList(requestParameters: AppAccessRequestApiUcAppAccessRequestGetMyAccessRequestListRequest = {}, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultPageAppAccessRequestResult> {
            return localVarFp.ucAppAccessRequestGetMyAccessRequestList(requestParameters.current, requestParameters.pageSize, requestParameters.status, requestParameters.sorts, requestParameters.filters, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for mgtAppAccessRequestApproveAppAccessRequest operation in AppAccessRequestApi.
 */
export interface AppAccessRequestApiMgtAppAccessRequestApproveAppAccessRequestRequest {
    readonly appAccessRequestReviewParam: AppAccessRequestReviewParam
}

/**
 * Request parameters for mgtAppAccessRequestGetAppAccessRequestList operation in AppAccessRequestApi.
 */
export interface AppAccessRequestApiMgtAppAccessRequestGetAppAccessRequestListRequest {
    /**
     * Current page, defaults to the first page
     */
    readonly current?: number

    /**
     * Page size, defaults to ten
     */
    readonly pageSize?: number

    /**
     * Status
     */
    readonly status?: MgtAppAccessRequestGetAppAccessRequestListStatusEnum

    /**
     * App name
     */
    readonly appName?: string

    /**
     * Username
     */
    readonly username?: string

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
 * Request parameters for mgtAppAccessRequestRejectAppAccessRequest operation in AppAccessRequestApi.
 */
export interface AppAccessRequestApiMgtAppAccessRequestRejectAppAccessRequestRequest {
    readonly appAccessRequestReviewParam: AppAccessRequestReviewParam
}

/**
 * Request parameters for ucAppAccessRequestCancelAppAccessRequest operation in AppAccessRequestApi.
 */
export interface AppAccessRequestApiUcAppAccessRequestCancelAppAccessRequestRequest {
    readonly id: string
}

/**
 * Request parameters for ucAppAccessRequestCreateAppAccessRequest operation in AppAccessRequestApi.
 */
export interface AppAccessRequestApiUcAppAccessRequestCreateAppAccessRequestRequest {
    readonly appAccessRequestCreateParam: AppAccessRequestCreateParam
}

/**
 * Request parameters for ucAppAccessRequestGetMyAccessRequestList operation in AppAccessRequestApi.
 */
export interface AppAccessRequestApiUcAppAccessRequestGetMyAccessRequestListRequest {
    /**
     * Current page, defaults to the first page
     */
    readonly current?: number

    /**
     * Page size, defaults to ten
     */
    readonly pageSize?: number

    /**
     * Status
     */
    readonly status?: UcAppAccessRequestGetMyAccessRequestListStatusEnum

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
 * AppAccessRequestApi - object-oriented interface
 */
export class AppAccessRequestApi extends BaseAPI {
    /**
     *
     * @summary Approve app access request
     * @param {AppAccessRequestApiMgtAppAccessRequestApproveAppAccessRequestRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAppAccessRequestApproveAppAccessRequest(requestParameters: AppAccessRequestApiMgtAppAccessRequestApproveAppAccessRequestRequest, options?: RawAxiosRequestConfig) {
        return AppAccessRequestApiFp(this.configuration).mgtAppAccessRequestApproveAppAccessRequest(requestParameters.appAccessRequestReviewParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get app access request list
     * @param {AppAccessRequestApiMgtAppAccessRequestGetAppAccessRequestListRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAppAccessRequestGetAppAccessRequestList(requestParameters: AppAccessRequestApiMgtAppAccessRequestGetAppAccessRequestListRequest = {}, options?: RawAxiosRequestConfig) {
        return AppAccessRequestApiFp(this.configuration).mgtAppAccessRequestGetAppAccessRequestList(requestParameters.current, requestParameters.pageSize, requestParameters.status, requestParameters.appName, requestParameters.username, requestParameters.sorts, requestParameters.filters, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Reject app access request
     * @param {AppAccessRequestApiMgtAppAccessRequestRejectAppAccessRequestRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAppAccessRequestRejectAppAccessRequest(requestParameters: AppAccessRequestApiMgtAppAccessRequestRejectAppAccessRequestRequest, options?: RawAxiosRequestConfig) {
        return AppAccessRequestApiFp(this.configuration).mgtAppAccessRequestRejectAppAccessRequest(requestParameters.appAccessRequestReviewParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Cancel app access request
     * @param {AppAccessRequestApiUcAppAccessRequestCancelAppAccessRequestRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public ucAppAccessRequestCancelAppAccessRequest(requestParameters: AppAccessRequestApiUcAppAccessRequestCancelAppAccessRequestRequest, options?: RawAxiosRequestConfig) {
        return AppAccessRequestApiFp(this.configuration).ucAppAccessRequestCancelAppAccessRequest(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Create app access request
     * @param {AppAccessRequestApiUcAppAccessRequestCreateAppAccessRequestRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public ucAppAccessRequestCreateAppAccessRequest(requestParameters: AppAccessRequestApiUcAppAccessRequestCreateAppAccessRequestRequest, options?: RawAxiosRequestConfig) {
        return AppAccessRequestApiFp(this.configuration).ucAppAccessRequestCreateAppAccessRequest(requestParameters.appAccessRequestCreateParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get my app access request list
     * @param {AppAccessRequestApiUcAppAccessRequestGetMyAccessRequestListRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public ucAppAccessRequestGetMyAccessRequestList(requestParameters: AppAccessRequestApiUcAppAccessRequestGetMyAccessRequestListRequest = {}, options?: RawAxiosRequestConfig) {
        return AppAccessRequestApiFp(this.configuration).ucAppAccessRequestGetMyAccessRequestList(requestParameters.current, requestParameters.pageSize, requestParameters.status, requestParameters.sorts, requestParameters.filters, options).then((request) => request(this.axios, this.basePath));
    }
}

export const MgtAppAccessRequestGetAppAccessRequestListStatusEnum = {
    Pending: 'PENDING',
    Approved: 'APPROVED',
    Rejected: 'REJECTED',
    Cancelled: 'CANCELLED',
} as const;
export type MgtAppAccessRequestGetAppAccessRequestListStatusEnum = typeof MgtAppAccessRequestGetAppAccessRequestListStatusEnum[keyof typeof MgtAppAccessRequestGetAppAccessRequestListStatusEnum];
export const UcAppAccessRequestGetMyAccessRequestListStatusEnum = {
    Pending: 'PENDING',
    Approved: 'APPROVED',
    Rejected: 'REJECTED',
    Cancelled: 'CANCELLED',
} as const;
export type UcAppAccessRequestGetMyAccessRequestListStatusEnum = typeof UcAppAccessRequestGetMyAccessRequestListStatusEnum[keyof typeof UcAppAccessRequestGetMyAccessRequestListStatusEnum];
