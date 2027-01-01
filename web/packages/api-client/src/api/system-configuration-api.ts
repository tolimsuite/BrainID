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
import { DUMMY_BASE_URL, assertParamExists, setSearchParams, serializeDataIfNeeded, toPathString, createRequestFunction } from '../common';
// @ts-ignore
import { BASE_PATH, type RequestArgs, BaseAPI, RequiredError, operationServerMap } from '../base';
// @ts-ignore
import type { ApiRestResultBoolean } from '../models';
// @ts-ignore
import type { ApiRestResultSystemConfigResult } from '../models';
// @ts-ignore
import type { ApiRestResultSystemUiConfigResult } from '../models';
// @ts-ignore
import type { SystemConfigSaveParam } from '../models';
// @ts-ignore
import type { SystemUiConfigSaveParam } from '../models';

/**
 * SystemConfigurationApi - axios parameter creator
 */
export const SystemConfigurationApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary Get system configuration
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSystemGetSystemConfig: async (options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/system/config`;
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }
            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options };
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;
            localVarHeaderParameter['Accept'] = 'application/json';
            setSearchParams(localVarUrlObj, localVarQueryParameter);
            let headersFromBaseOptions = baseOptions && baseOptions.headers ? baseOptions.headers : {};
            localVarRequestOptions.headers = { ...localVarHeaderParameter, ...headersFromBaseOptions, ...options.headers };
            return { url: toPathString(localVarUrlObj), options: localVarRequestOptions };
        },
        /**
         *
         * @summary Refresh system configuration cache
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSystemRefreshCache: async (options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/system/refresh_cache`;
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }
            const localVarRequestOptions = { method: 'POST', ...baseOptions, ...options };
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;
            localVarHeaderParameter['Accept'] = 'application/json';
            setSearchParams(localVarUrlObj, localVarQueryParameter);
            let headersFromBaseOptions = baseOptions && baseOptions.headers ? baseOptions.headers : {};
            localVarRequestOptions.headers = { ...localVarHeaderParameter, ...headersFromBaseOptions, ...options.headers };
            return { url: toPathString(localVarUrlObj), options: localVarRequestOptions };
        },
        /**
         *
         * @summary Restore default system configuration
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSystemRestoreDefaults: async (options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/system/restore`;
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }
            const localVarRequestOptions = { method: 'POST', ...baseOptions, ...options };
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;
            localVarHeaderParameter['Accept'] = 'application/json';
            setSearchParams(localVarUrlObj, localVarQueryParameter);
            let headersFromBaseOptions = baseOptions && baseOptions.headers ? baseOptions.headers : {};
            localVarRequestOptions.headers = { ...localVarHeaderParameter, ...headersFromBaseOptions, ...options.headers };
            return { url: toPathString(localVarUrlObj), options: localVarRequestOptions };
        },
        /**
         *
         * @summary Save system configuration
         * @param {SystemConfigSaveParam} systemConfigSaveParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSystemSaveSystemConfig: async (systemConfigSaveParam: SystemConfigSaveParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            assertParamExists('mgtSystemSaveSystemConfig', 'systemConfigSaveParam', systemConfigSaveParam);
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/system/save`;
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }
            const localVarRequestOptions = { method: 'POST', ...baseOptions, ...options };
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;
            const localVarFormParams = new FormData();
            if (systemConfigSaveParam.name !== undefined) {
                localVarFormParams.append('name', systemConfigSaveParam.name);
            }
            if (systemConfigSaveParam.icon !== undefined) {
                localVarFormParams.append('icon', systemConfigSaveParam.icon);
            }
            if (systemConfigSaveParam.removeIcon !== undefined) {
                localVarFormParams.append('removeIcon', String(systemConfigSaveParam.removeIcon));
            }
            localVarHeaderParameter['Accept'] = 'application/json';
            let headersFromBaseOptions = baseOptions && baseOptions.headers ? baseOptions.headers : {};
            localVarRequestOptions.headers = { ...localVarHeaderParameter, ...headersFromBaseOptions, ...options.headers };
            localVarRequestOptions.data = localVarFormParams;
            return { url: toPathString(localVarUrlObj), options: localVarRequestOptions };
        },
        /**
         *
         * @summary Get system UI configuration
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSystemGetUiConfig: async (options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/system/ui`;
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }
            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options };
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;
            localVarHeaderParameter['Accept'] = 'application/json';
            setSearchParams(localVarUrlObj, localVarQueryParameter);
            let headersFromBaseOptions = baseOptions && baseOptions.headers ? baseOptions.headers : {};
            localVarRequestOptions.headers = { ...localVarHeaderParameter, ...headersFromBaseOptions, ...options.headers };
            return { url: toPathString(localVarUrlObj), options: localVarRequestOptions };
        },
        /**
         *
         * @summary Save system UI configuration
         * @param {SystemUiConfigSaveParam} systemUiConfigSaveParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSystemSaveUiConfig: async (systemUiConfigSaveParam: SystemUiConfigSaveParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            assertParamExists('mgtSystemSaveUiConfig', 'systemUiConfigSaveParam', systemUiConfigSaveParam);
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/system/ui`;
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }
            const localVarRequestOptions = { method: 'POST', ...baseOptions, ...options };
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;
            localVarHeaderParameter['Content-Type'] = 'application/json';
            localVarHeaderParameter['Accept'] = 'application/json';
            setSearchParams(localVarUrlObj, localVarQueryParameter);
            let headersFromBaseOptions = baseOptions && baseOptions.headers ? baseOptions.headers : {};
            localVarRequestOptions.headers = { ...localVarHeaderParameter, ...headersFromBaseOptions, ...options.headers };
            localVarRequestOptions.data = serializeDataIfNeeded(systemUiConfigSaveParam, localVarRequestOptions, configuration);
            return { url: toPathString(localVarUrlObj), options: localVarRequestOptions };
        },
        /**
         *
         * @summary Restore default system UI configuration
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSystemRestoreUiConfig: async (options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/system/ui/restore`;
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }
            const localVarRequestOptions = { method: 'POST', ...baseOptions, ...options };
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;
            localVarHeaderParameter['Accept'] = 'application/json';
            setSearchParams(localVarUrlObj, localVarQueryParameter);
            let headersFromBaseOptions = baseOptions && baseOptions.headers ? baseOptions.headers : {};
            localVarRequestOptions.headers = { ...localVarHeaderParameter, ...headersFromBaseOptions, ...options.headers };
            return { url: toPathString(localVarUrlObj), options: localVarRequestOptions };
        },
        /**
         *
         * @summary Get public system configuration
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        publicSystemGetSystemConfig: async (options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/system/config`;
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }
            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options };
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;
            localVarHeaderParameter['Accept'] = 'application/json';
            setSearchParams(localVarUrlObj, localVarQueryParameter);
            let headersFromBaseOptions = baseOptions && baseOptions.headers ? baseOptions.headers : {};
            localVarRequestOptions.headers = { ...localVarHeaderParameter, ...headersFromBaseOptions, ...options.headers };
            return { url: toPathString(localVarUrlObj), options: localVarRequestOptions };
        },
        /**
         *
         * @summary Get system icon
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        publicSystemGetSystemIcon: async (options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/system/icon`;
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }
            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options, responseType: 'blob' };
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;
            localVarHeaderParameter['Accept'] = 'image/*';
            setSearchParams(localVarUrlObj, localVarQueryParameter);
            let headersFromBaseOptions = baseOptions && baseOptions.headers ? baseOptions.headers : {};
            localVarRequestOptions.headers = { ...localVarHeaderParameter, ...headersFromBaseOptions, ...options.headers };
            return { url: toPathString(localVarUrlObj), options: localVarRequestOptions };
        },
    };
};

/**
 * SystemConfigurationApi - functional programming interface
 */
export const SystemConfigurationApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = SystemConfigurationApiAxiosParamCreator(configuration);
    return {
        async mgtSystemGetSystemConfig(options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultSystemConfigResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtSystemGetSystemConfig(options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SystemConfigurationApi.mgtSystemGetSystemConfig']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        async mgtSystemRefreshCache(options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtSystemRefreshCache(options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SystemConfigurationApi.mgtSystemRefreshCache']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        async mgtSystemRestoreDefaults(options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtSystemRestoreDefaults(options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SystemConfigurationApi.mgtSystemRestoreDefaults']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        async mgtSystemSaveSystemConfig(systemConfigSaveParam: SystemConfigSaveParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtSystemSaveSystemConfig(systemConfigSaveParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SystemConfigurationApi.mgtSystemSaveSystemConfig']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        async mgtSystemGetUiConfig(options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultSystemUiConfigResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtSystemGetUiConfig(options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SystemConfigurationApi.mgtSystemGetUiConfig']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        async mgtSystemSaveUiConfig(systemUiConfigSaveParam: SystemUiConfigSaveParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtSystemSaveUiConfig(systemUiConfigSaveParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SystemConfigurationApi.mgtSystemSaveUiConfig']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        async mgtSystemRestoreUiConfig(options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtSystemRestoreUiConfig(options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SystemConfigurationApi.mgtSystemRestoreUiConfig']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        async publicSystemGetSystemConfig(options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultSystemConfigResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.publicSystemGetSystemConfig(options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SystemConfigurationApi.publicSystemGetSystemConfig']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        async publicSystemGetSystemIcon(options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<Blob>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.publicSystemGetSystemIcon(options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SystemConfigurationApi.publicSystemGetSystemIcon']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    };
};

export interface SystemConfigurationApiMgtSystemSaveSystemConfigRequest {
    readonly systemConfigSaveParam: SystemConfigSaveParam;
}

export interface SystemConfigurationApiMgtSystemSaveUiConfigRequest {
    readonly systemUiConfigSaveParam: SystemUiConfigSaveParam;
}

export class SystemConfigurationApi extends BaseAPI {
    public mgtSystemGetSystemConfig(options?: RawAxiosRequestConfig) {
        return SystemConfigurationApiFp(this.configuration).mgtSystemGetSystemConfig(options).then((request) => request(this.axios, this.basePath));
    }

    public mgtSystemRefreshCache(options?: RawAxiosRequestConfig) {
        return SystemConfigurationApiFp(this.configuration).mgtSystemRefreshCache(options).then((request) => request(this.axios, this.basePath));
    }

    public mgtSystemRestoreDefaults(options?: RawAxiosRequestConfig) {
        return SystemConfigurationApiFp(this.configuration).mgtSystemRestoreDefaults(options).then((request) => request(this.axios, this.basePath));
    }

    public mgtSystemSaveSystemConfig(requestParameters: SystemConfigurationApiMgtSystemSaveSystemConfigRequest, options?: RawAxiosRequestConfig) {
        return SystemConfigurationApiFp(this.configuration).mgtSystemSaveSystemConfig(requestParameters.systemConfigSaveParam, options).then((request) => request(this.axios, this.basePath));
    }

    public mgtSystemGetUiConfig(options?: RawAxiosRequestConfig) {
        return SystemConfigurationApiFp(this.configuration).mgtSystemGetUiConfig(options).then((request) => request(this.axios, this.basePath));
    }

    public mgtSystemSaveUiConfig(requestParameters: SystemConfigurationApiMgtSystemSaveUiConfigRequest, options?: RawAxiosRequestConfig) {
        return SystemConfigurationApiFp(this.configuration).mgtSystemSaveUiConfig(requestParameters.systemUiConfigSaveParam, options).then((request) => request(this.axios, this.basePath));
    }

    public mgtSystemRestoreUiConfig(options?: RawAxiosRequestConfig) {
        return SystemConfigurationApiFp(this.configuration).mgtSystemRestoreUiConfig(options).then((request) => request(this.axios, this.basePath));
    }

    public publicSystemGetSystemConfig(options?: RawAxiosRequestConfig) {
        return SystemConfigurationApiFp(this.configuration).publicSystemGetSystemConfig(options).then((request) => request(this.axios, this.basePath));
    }

    public publicSystemGetSystemIcon(options?: RawAxiosRequestConfig) {
        return SystemConfigurationApiFp(this.configuration).publicSystemGetSystemIcon(options).then((request) => request(this.axios, this.basePath));
    }
}
