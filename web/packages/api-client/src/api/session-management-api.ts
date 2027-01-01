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
import type { ApiRestResultListOnlineSession } from '../models';
/**
 * SessionManagementApi - axios parameter creator
 */
export const SessionManagementApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary List online sessions
         * @param {string} [username] Username
         * @param {string} [userType] User type
         * @param {string} [userId] User ID
         * @param {string} [appCode] Application code
         * @param {string} [loginType] Login type
         * @param {string} [deviceId] Device ID
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucSessionManageList: async (username?: string, userType?: string, userId?: string, appCode?: string, loginType?: string, deviceId?: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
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

            if (username !== undefined) {
                localVarQueryParameter['username'] = username;
            }

            if (userType !== undefined) {
                localVarQueryParameter['userType'] = userType;
            }

            if (userId !== undefined) {
                localVarQueryParameter['userId'] = userId;
            }

            if (appCode !== undefined) {
                localVarQueryParameter['appCode'] = appCode;
            }

            if (loginType !== undefined) {
                localVarQueryParameter['loginType'] = loginType;
            }

            if (deviceId !== undefined) {
                localVarQueryParameter['deviceId'] = deviceId;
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
         * @summary Terminate sessions
         * @param {string} [sessionIds] Session IDs
         * @param {string} [deviceId] Device ID
         * @param {string} [deviceIds] Device IDs
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucSessionManageRemove: async (sessionIds?: string, deviceId?: string, deviceIds?: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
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

            if (sessionIds !== undefined) {
                localVarQueryParameter['sessionIds'] = sessionIds;
            }

            if (deviceId !== undefined) {
                localVarQueryParameter['deviceId'] = deviceId;
            }

            if (deviceIds !== undefined) {
                localVarQueryParameter['deviceIds'] = deviceIds;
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
         * @summary Terminate all user sessions
         * @param {string} [userId] User ID
         * @param {string} [username] Username
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSessionManageRemoveAll: async (userId?: string, username?: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/session/remove_all`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'DELETE', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            if (userId !== undefined) {
                localVarQueryParameter['userId'] = userId;
            }

            if (username !== undefined) {
                localVarQueryParameter['username'] = username;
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
         * @summary Terminate user sessions by device
         * @param {string} [userId] User ID
         * @param {string} [username] Username
         * @param {string} [deviceId] Device ID
         * @param {string} [deviceIds] Device IDs
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSessionManageRemoveByDevice: async (userId?: string, username?: string, deviceId?: string, deviceIds?: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/session/remove_by_device`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'DELETE', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            if (userId !== undefined) {
                localVarQueryParameter['userId'] = userId;
            }

            if (username !== undefined) {
                localVarQueryParameter['username'] = username;
            }

            if (deviceId !== undefined) {
                localVarQueryParameter['deviceId'] = deviceId;
            }

            if (deviceIds !== undefined) {
                localVarQueryParameter['deviceIds'] = deviceIds;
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
         * @summary Terminate current user sessions by device
         * @param {string} [deviceId] Device ID
         * @param {string} [deviceIds] Device IDs
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucSessionManageRemoveDevice: async (deviceId?: string, deviceIds?: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/session/device/remove`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'DELETE', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            if (deviceId !== undefined) {
                localVarQueryParameter['deviceId'] = deviceId;
            }

            if (deviceIds !== undefined) {
                localVarQueryParameter['deviceIds'] = deviceIds;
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
 * SessionManagementApi - functional programming interface
 */
export const SessionManagementApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = SessionManagementApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary List online sessions
         * @param {string} [username] Username
         * @param {string} [userType] User type
         * @param {string} [userId] User ID
         * @param {string} [appCode] Application code
         * @param {string} [loginType] Login type
         * @param {string} [deviceId] Device ID
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async ucSessionManageList(username?: string, userType?: string, userId?: string, appCode?: string, loginType?: string, deviceId?: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultListOnlineSession>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.ucSessionManageList(username, userType, userId, appCode, loginType, deviceId, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SessionManagementApi.ucSessionManageList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Terminate sessions
         * @param {string} [sessionIds] Session IDs
         * @param {string} [deviceId] Device ID
         * @param {string} [deviceIds] Device IDs
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async ucSessionManageRemove(sessionIds?: string, deviceId?: string, deviceIds?: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.ucSessionManageRemove(sessionIds, deviceId, deviceIds, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SessionManagementApi.ucSessionManageRemove']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Terminate all user sessions
         * @param {string} [userId] User ID
         * @param {string} [username] Username
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtSessionManageRemoveAll(userId?: string, username?: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtSessionManageRemoveAll(userId, username, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SessionManagementApi.mgtSessionManageRemoveAll']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Terminate user sessions by device
         * @param {string} [userId] User ID
         * @param {string} [username] Username
         * @param {string} [deviceId] Device ID
         * @param {string} [deviceIds] Device IDs
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtSessionManageRemoveByDevice(userId?: string, username?: string, deviceId?: string, deviceIds?: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtSessionManageRemoveByDevice(userId, username, deviceId, deviceIds, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SessionManagementApi.mgtSessionManageRemoveByDevice']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Terminate current user sessions by device
         * @param {string} [deviceId] Device ID
         * @param {string} [deviceIds] Device IDs
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async ucSessionManageRemoveDevice(deviceId?: string, deviceIds?: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.ucSessionManageRemoveDevice(deviceId, deviceIds, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SessionManagementApi.ucSessionManageRemoveDevice']?.[localVarOperationServerIndex]?.url;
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
         * @param {SessionManagementApiUcSessionManageListRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucSessionManageList(requestParameters: SessionManagementApiUcSessionManageListRequest = {}, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultListOnlineSession> {
            return localVarFp.ucSessionManageList(requestParameters.username, requestParameters.userType, requestParameters.userId, requestParameters.appCode, requestParameters.loginType, requestParameters.deviceId, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Terminate sessions
         * @param {SessionManagementApiUcSessionManageRemoveRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucSessionManageRemove(requestParameters: SessionManagementApiUcSessionManageRemoveRequest = {}, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.ucSessionManageRemove(requestParameters.sessionIds, requestParameters.deviceId, requestParameters.deviceIds, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Terminate all user sessions
         * @param {SessionManagementApiMgtSessionManageRemoveAllRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSessionManageRemoveAll(requestParameters: SessionManagementApiMgtSessionManageRemoveAllRequest = {}, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtSessionManageRemoveAll(requestParameters.userId, requestParameters.username, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Terminate user sessions by device
         * @param {SessionManagementApiMgtSessionManageRemoveByDeviceRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSessionManageRemoveByDevice(requestParameters: SessionManagementApiMgtSessionManageRemoveByDeviceRequest = {}, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtSessionManageRemoveByDevice(requestParameters.userId, requestParameters.username, requestParameters.deviceId, requestParameters.deviceIds, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Terminate current user sessions by device
         * @param {SessionManagementApiUcSessionManageRemoveDeviceRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucSessionManageRemoveDevice(requestParameters: SessionManagementApiUcSessionManageRemoveDeviceRequest = {}, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.ucSessionManageRemoveDevice(requestParameters.deviceId, requestParameters.deviceIds, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for ucSessionManageList operation in SessionManagementApi.
 */
export interface SessionManagementApiUcSessionManageListRequest {
    /**
     * Username
     */
    readonly username?: string

    /**
     * User type
     */
    readonly userType?: string

    /**
     * User ID
     */
    readonly userId?: string

    /**
     * Application code
     */
    readonly appCode?: string

    /**
     * Login type
     */
    readonly loginType?: string

    /**
     * Device ID
     */
    readonly deviceId?: string
}

/**
 * Request parameters for ucSessionManageRemove operation in SessionManagementApi.
 */
export interface SessionManagementApiUcSessionManageRemoveRequest {
    /**
     * Session IDs
     */
    readonly sessionIds?: string

    /**
     * Device ID
     */
    readonly deviceId?: string

    /**
     * Device IDs
     */
    readonly deviceIds?: string
}

/**
 * Request parameters for mgtSessionManageRemoveAll operation in SessionManagementApi.
 */
export interface SessionManagementApiMgtSessionManageRemoveAllRequest {
    /**
     * User ID
     */
    readonly userId?: string

    /**
     * Username
     */
    readonly username?: string
}

/**
 * Request parameters for mgtSessionManageRemoveByDevice operation in SessionManagementApi.
 */
export interface SessionManagementApiMgtSessionManageRemoveByDeviceRequest {
    /**
     * User ID
     */
    readonly userId?: string

    /**
     * Username
     */
    readonly username?: string

    /**
     * Device ID
     */
    readonly deviceId?: string

    /**
     * Device IDs
     */
    readonly deviceIds?: string
}

/**
 * Request parameters for ucSessionManageRemoveDevice operation in SessionManagementApi.
 */
export interface SessionManagementApiUcSessionManageRemoveDeviceRequest {
    /**
     * Device ID
     */
    readonly deviceId?: string

    /**
     * Device IDs
     */
    readonly deviceIds?: string
}

/**
 * SessionManagementApi - object-oriented interface
 */
export class SessionManagementApi extends BaseAPI {
    /**
     *
     * @summary List online sessions
     * @param {SessionManagementApiUcSessionManageListRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public ucSessionManageList(requestParameters: SessionManagementApiUcSessionManageListRequest = {}, options?: RawAxiosRequestConfig) {
        return SessionManagementApiFp(this.configuration).ucSessionManageList(requestParameters.username, requestParameters.userType, requestParameters.userId, requestParameters.appCode, requestParameters.loginType, requestParameters.deviceId, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Terminate sessions
     * @param {SessionManagementApiUcSessionManageRemoveRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public ucSessionManageRemove(requestParameters: SessionManagementApiUcSessionManageRemoveRequest = {}, options?: RawAxiosRequestConfig) {
        return SessionManagementApiFp(this.configuration).ucSessionManageRemove(requestParameters.sessionIds, requestParameters.deviceId, requestParameters.deviceIds, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Terminate all user sessions
     * @param {SessionManagementApiMgtSessionManageRemoveAllRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtSessionManageRemoveAll(requestParameters: SessionManagementApiMgtSessionManageRemoveAllRequest = {}, options?: RawAxiosRequestConfig) {
        return SessionManagementApiFp(this.configuration).mgtSessionManageRemoveAll(requestParameters.userId, requestParameters.username, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Terminate user sessions by device
     * @param {SessionManagementApiMgtSessionManageRemoveByDeviceRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtSessionManageRemoveByDevice(requestParameters: SessionManagementApiMgtSessionManageRemoveByDeviceRequest = {}, options?: RawAxiosRequestConfig) {
        return SessionManagementApiFp(this.configuration).mgtSessionManageRemoveByDevice(requestParameters.userId, requestParameters.username, requestParameters.deviceId, requestParameters.deviceIds, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Terminate current user sessions by device
     * @param {SessionManagementApiUcSessionManageRemoveDeviceRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public ucSessionManageRemoveDevice(requestParameters: SessionManagementApiUcSessionManageRemoveDeviceRequest = {}, options?: RawAxiosRequestConfig) {
        return SessionManagementApiFp(this.configuration).ucSessionManageRemoveDevice(requestParameters.deviceId, requestParameters.deviceIds, options).then((request) => request(this.axios, this.basePath));
    }
}
