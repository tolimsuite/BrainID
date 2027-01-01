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
import type { ApiRestResultStorageProviderConfigResult } from '../models';
// @ts-ignore
import type { StorageConfigSaveParam } from '../models';
/**
 * StorageConfigurationApi - axios parameter creator
 */
export const StorageConfigurationApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary Disable storage service
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtStorageDisableStorage: async (options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/storage/disable`;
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
         * @summary Get storage configuration
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtStorageGetStorageConfig: async (options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/storage/config`;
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
         * @summary Save storage configuration
         * @param {StorageConfigSaveParam} storageConfigSaveParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtStorageSaveStorageConfig: async (storageConfigSaveParam: StorageConfigSaveParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'storageConfigSaveParam' is not null or undefined
            assertParamExists('mgtStorageSaveStorageConfig', 'storageConfigSaveParam', storageConfigSaveParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/storage/save`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(storageConfigSaveParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
    }
};

/**
 * StorageConfigurationApi - functional programming interface
 */
export const StorageConfigurationApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = StorageConfigurationApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary Disable storage service
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtStorageDisableStorage(options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtStorageDisableStorage(options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['StorageConfigurationApi.mgtStorageDisableStorage']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get storage configuration
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtStorageGetStorageConfig(options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultStorageProviderConfigResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtStorageGetStorageConfig(options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['StorageConfigurationApi.mgtStorageGetStorageConfig']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Save storage configuration
         * @param {StorageConfigSaveParam} storageConfigSaveParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtStorageSaveStorageConfig(storageConfigSaveParam: StorageConfigSaveParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtStorageSaveStorageConfig(storageConfigSaveParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['StorageConfigurationApi.mgtStorageSaveStorageConfig']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * StorageConfigurationApi - factory interface
 */
export const StorageConfigurationApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = StorageConfigurationApiFp(configuration)
    return {
        /**
         *
         * @summary Disable storage service
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtStorageDisableStorage(options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtStorageDisableStorage(options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get storage configuration
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtStorageGetStorageConfig(options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultStorageProviderConfigResult> {
            return localVarFp.mgtStorageGetStorageConfig(options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Save storage configuration
         * @param {StorageConfigurationApiMgtStorageSaveStorageConfigRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtStorageSaveStorageConfig(requestParameters: StorageConfigurationApiMgtStorageSaveStorageConfigRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtStorageSaveStorageConfig(requestParameters.storageConfigSaveParam, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for mgtStorageSaveStorageConfig operation in StorageConfigurationApi.
 */
export interface StorageConfigurationApiMgtStorageSaveStorageConfigRequest {
    readonly storageConfigSaveParam: StorageConfigSaveParam
}

/**
 * StorageConfigurationApi - object-oriented interface
 */
export class StorageConfigurationApi extends BaseAPI {
    /**
     *
     * @summary Disable storage service
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtStorageDisableStorage(options?: RawAxiosRequestConfig) {
        return StorageConfigurationApiFp(this.configuration).mgtStorageDisableStorage(options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get storage configuration
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtStorageGetStorageConfig(options?: RawAxiosRequestConfig) {
        return StorageConfigurationApiFp(this.configuration).mgtStorageGetStorageConfig(options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Save storage configuration
     * @param {StorageConfigurationApiMgtStorageSaveStorageConfigRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtStorageSaveStorageConfig(requestParameters: StorageConfigurationApiMgtStorageSaveStorageConfigRequest, options?: RawAxiosRequestConfig) {
        return StorageConfigurationApiFp(this.configuration).mgtStorageSaveStorageConfig(requestParameters.storageConfigSaveParam, options).then((request) => request(this.axios, this.basePath));
    }
}
