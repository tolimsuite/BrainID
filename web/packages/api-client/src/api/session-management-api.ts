/* tslint:disable */
/* eslint-disable */
/**
 * BrainID
 * BrainID identity and authorization API
 *
 * The version of the OpenAPI document: 0.1.11-ga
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
import type { ApiRestResultListOnlineSession } from '../models';
/**
 * SessionManagementApi - axios parameter creator
 */
export const SessionManagementApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary List online sessions
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucSessionManageList: async (options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/session/list`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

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
         * @summary Terminate sessions
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucSessionManageRemove: async (options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/session/remove`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'DELETE', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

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
 * SessionManagementApi - functional programming interface
 */
export const SessionManagementApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = SessionManagementApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary List online sessions
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async ucSessionManageList(options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultListOnlineSession>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.ucSessionManageList(options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SessionManagementApi.ucSessionManageList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Terminate sessions
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async ucSessionManageRemove(options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.ucSessionManageRemove(options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SessionManagementApi.ucSessionManageRemove']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * SessionManagementApi - factory interface
 */
export const SessionManagementApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = SessionManagementApiFp(configuration)
    return {
        /**
         *
         * @summary List online sessions
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucSessionManageList(options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultListOnlineSession> {
            return localVarFp.ucSessionManageList(options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Terminate sessions
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucSessionManageRemove(options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.ucSessionManageRemove(options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * SessionManagementApi - object-oriented interface
 */
export class SessionManagementApi extends BaseAPI {
    /**
     *
     * @summary List online sessions
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public ucSessionManageList(options?: RawAxiosRequestConfig) {
        return SessionManagementApiFp(this.configuration).ucSessionManageList(options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Terminate sessions
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public ucSessionManageRemove(options?: RawAxiosRequestConfig) {
        return SessionManagementApiFp(this.configuration).ucSessionManageRemove(options).then((request) => request(this.axios, this.basePath));
    }
}
