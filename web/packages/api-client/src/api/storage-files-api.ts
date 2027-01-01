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
import type { ApiRestResultObject } from '../models';
/**
 * StorageFilesApi - axios parameter creator
 */
export const StorageFilesApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary Get storage file URL
         * @param {string} path File path
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        communalStorageFileGetUrl: async (path: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'path' is not null or undefined
            assertParamExists('communalStorageFileGetUrl', 'path', path)
            const localVarPath = `/apis/brainid.tolim.cn/v1/storage/get`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            if (path !== undefined) {
                localVarQueryParameter['path'] = path;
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
         * @summary Upload file
         * @param {File} file File
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        communalStorageFileUploadFile: async (file: File, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'file' is not null or undefined
            assertParamExists('communalStorageFileUploadFile', 'file', file)
            const localVarPath = `/apis/brainid.tolim.cn/v1/storage/upload`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'POST', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarFormParams = new FormData();

            if (file !== undefined) {
                localVarFormParams.append('file', file);
            }

            localVarHeaderParameter['Accept'] = 'application/json';

            let headersFromBaseOptions = baseOptions && baseOptions.headers ? baseOptions.headers : {};
            localVarRequestOptions.headers = {...localVarHeaderParameter, ...headersFromBaseOptions, ...options.headers};
            localVarRequestOptions.data = localVarFormParams;

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
    }
};

/**
 * StorageFilesApi - functional programming interface
 */
export const StorageFilesApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = StorageFilesApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary Get storage file URL
         * @param {string} path File path
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async communalStorageFileGetUrl(path: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultObject>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.communalStorageFileGetUrl(path, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['StorageFilesApi.communalStorageFileGetUrl']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Upload file
         * @param {File} file File
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async communalStorageFileUploadFile(file: File, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultObject>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.communalStorageFileUploadFile(file, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['StorageFilesApi.communalStorageFileUploadFile']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * StorageFilesApi - factory interface
 */
export const StorageFilesApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = StorageFilesApiFp(configuration)
    return {
        /**
         *
         * @summary Get storage file URL
         * @param {StorageFilesApiCommunalStorageFileGetUrlRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        communalStorageFileGetUrl(requestParameters: StorageFilesApiCommunalStorageFileGetUrlRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultObject> {
            return localVarFp.communalStorageFileGetUrl(requestParameters.path, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Upload file
         * @param {StorageFilesApiCommunalStorageFileUploadFileRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        communalStorageFileUploadFile(requestParameters: StorageFilesApiCommunalStorageFileUploadFileRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultObject> {
            return localVarFp.communalStorageFileUploadFile(requestParameters.file, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for communalStorageFileGetUrl operation in StorageFilesApi.
 */
export interface StorageFilesApiCommunalStorageFileGetUrlRequest {
    /**
     * File path
     */
    readonly path: string
}

/**
 * Request parameters for communalStorageFileUploadFile operation in StorageFilesApi.
 */
export interface StorageFilesApiCommunalStorageFileUploadFileRequest {
    /**
     * File
     */
    readonly file: File
}

/**
 * StorageFilesApi - object-oriented interface
 */
export class StorageFilesApi extends BaseAPI {
    /**
     *
     * @summary Get storage file URL
     * @param {StorageFilesApiCommunalStorageFileGetUrlRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public communalStorageFileGetUrl(requestParameters: StorageFilesApiCommunalStorageFileGetUrlRequest, options?: RawAxiosRequestConfig) {
        return StorageFilesApiFp(this.configuration).communalStorageFileGetUrl(requestParameters.path, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Upload file
     * @param {StorageFilesApiCommunalStorageFileUploadFileRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public communalStorageFileUploadFile(requestParameters: StorageFilesApiCommunalStorageFileUploadFileRequest, options?: RawAxiosRequestConfig) {
        return StorageFilesApiFp(this.configuration).communalStorageFileUploadFile(requestParameters.file, options).then((request) => request(this.axios, this.basePath));
    }
}
