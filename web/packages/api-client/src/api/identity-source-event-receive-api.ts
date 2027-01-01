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
/**
 * IdentitySourceEventReceiveApi - axios parameter creator
 */
export const IdentitySourceEventReceiveApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @param {string} code
         * @param {string} [body]
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        deleteSynchronizerEventReceiveByCode: async (code: string, body?: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'code' is not null or undefined
            assertParamExists('deleteSynchronizerEventReceiveByCode', 'code', code)
            const localVarPath = `/apis/brainid.tolim.cn/v1/synchronizer/event_receive/{code}`
                .replace('{code}', encodeURIComponent(String(code)));
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'DELETE', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            localVarHeaderParameter['Content-Type'] = 'application/json';
            localVarHeaderParameter['Accept'] = '*/*';

            setSearchParams(localVarUrlObj, localVarQueryParameter);
            let headersFromBaseOptions = baseOptions && baseOptions.headers ? baseOptions.headers : {};
            localVarRequestOptions.headers = {...localVarHeaderParameter, ...headersFromBaseOptions, ...options.headers};
            localVarRequestOptions.data = serializeDataIfNeeded(body, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @param {string} code
         * @param {string} body
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        getSynchronizerEventReceiveByCode: async (code: string, body: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'code' is not null or undefined
            assertParamExists('getSynchronizerEventReceiveByCode', 'code', code)
            // verify required parameter 'body' is not null or undefined
            assertParamExists('getSynchronizerEventReceiveByCode', 'body', body)
            const localVarPath = `/apis/brainid.tolim.cn/v1/synchronizer/event_receive/{code}`
                .replace('{code}', encodeURIComponent(String(code)));
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            if (body !== undefined) {
                localVarQueryParameter['body'] = body;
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
         * @param {string} code
         * @param {string} [body]
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        headSynchronizerEventReceiveByCode: async (code: string, body?: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'code' is not null or undefined
            assertParamExists('headSynchronizerEventReceiveByCode', 'code', code)
            const localVarPath = `/apis/brainid.tolim.cn/v1/synchronizer/event_receive/{code}`
                .replace('{code}', encodeURIComponent(String(code)));
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'HEAD', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            localVarHeaderParameter['Content-Type'] = 'application/json';
            localVarHeaderParameter['Accept'] = '*/*';

            setSearchParams(localVarUrlObj, localVarQueryParameter);
            let headersFromBaseOptions = baseOptions && baseOptions.headers ? baseOptions.headers : {};
            localVarRequestOptions.headers = {...localVarHeaderParameter, ...headersFromBaseOptions, ...options.headers};
            localVarRequestOptions.data = serializeDataIfNeeded(body, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @param {string} code
         * @param {string} [body]
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        optionsSynchronizerEventReceiveByCode: async (code: string, body?: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'code' is not null or undefined
            assertParamExists('optionsSynchronizerEventReceiveByCode', 'code', code)
            const localVarPath = `/apis/brainid.tolim.cn/v1/synchronizer/event_receive/{code}`
                .replace('{code}', encodeURIComponent(String(code)));
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'OPTIONS', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            localVarHeaderParameter['Content-Type'] = 'application/json';
            localVarHeaderParameter['Accept'] = '*/*';

            setSearchParams(localVarUrlObj, localVarQueryParameter);
            let headersFromBaseOptions = baseOptions && baseOptions.headers ? baseOptions.headers : {};
            localVarRequestOptions.headers = {...localVarHeaderParameter, ...headersFromBaseOptions, ...options.headers};
            localVarRequestOptions.data = serializeDataIfNeeded(body, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @param {string} code
         * @param {string} [body]
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        patchSynchronizerEventReceiveByCode: async (code: string, body?: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'code' is not null or undefined
            assertParamExists('patchSynchronizerEventReceiveByCode', 'code', code)
            const localVarPath = `/apis/brainid.tolim.cn/v1/synchronizer/event_receive/{code}`
                .replace('{code}', encodeURIComponent(String(code)));
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'PATCH', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            localVarHeaderParameter['Content-Type'] = 'application/json';
            localVarHeaderParameter['Accept'] = '*/*';

            setSearchParams(localVarUrlObj, localVarQueryParameter);
            let headersFromBaseOptions = baseOptions && baseOptions.headers ? baseOptions.headers : {};
            localVarRequestOptions.headers = {...localVarHeaderParameter, ...headersFromBaseOptions, ...options.headers};
            localVarRequestOptions.data = serializeDataIfNeeded(body, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @param {string} code
         * @param {string} [body]
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        postSynchronizerEventReceiveByCode: async (code: string, body?: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'code' is not null or undefined
            assertParamExists('postSynchronizerEventReceiveByCode', 'code', code)
            const localVarPath = `/apis/brainid.tolim.cn/v1/synchronizer/event_receive/{code}`
                .replace('{code}', encodeURIComponent(String(code)));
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
            localVarHeaderParameter['Accept'] = '*/*';

            setSearchParams(localVarUrlObj, localVarQueryParameter);
            let headersFromBaseOptions = baseOptions && baseOptions.headers ? baseOptions.headers : {};
            localVarRequestOptions.headers = {...localVarHeaderParameter, ...headersFromBaseOptions, ...options.headers};
            localVarRequestOptions.data = serializeDataIfNeeded(body, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @param {string} code
         * @param {string} [body]
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        putSynchronizerEventReceiveByCode: async (code: string, body?: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'code' is not null or undefined
            assertParamExists('putSynchronizerEventReceiveByCode', 'code', code)
            const localVarPath = `/apis/brainid.tolim.cn/v1/synchronizer/event_receive/{code}`
                .replace('{code}', encodeURIComponent(String(code)));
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
            localVarHeaderParameter['Accept'] = '*/*';

            setSearchParams(localVarUrlObj, localVarQueryParameter);
            let headersFromBaseOptions = baseOptions && baseOptions.headers ? baseOptions.headers : {};
            localVarRequestOptions.headers = {...localVarHeaderParameter, ...headersFromBaseOptions, ...options.headers};
            localVarRequestOptions.data = serializeDataIfNeeded(body, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
    }
};

/**
 * IdentitySourceEventReceiveApi - functional programming interface
 */
export const IdentitySourceEventReceiveApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = IdentitySourceEventReceiveApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @param {string} code
         * @param {string} [body]
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async deleteSynchronizerEventReceiveByCode(code: string, body?: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<object>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.deleteSynchronizerEventReceiveByCode(code, body, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['IdentitySourceEventReceiveApi.deleteSynchronizerEventReceiveByCode']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @param {string} code
         * @param {string} body
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async getSynchronizerEventReceiveByCode(code: string, body: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<object>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.getSynchronizerEventReceiveByCode(code, body, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['IdentitySourceEventReceiveApi.getSynchronizerEventReceiveByCode']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @param {string} code
         * @param {string} [body]
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async headSynchronizerEventReceiveByCode(code: string, body?: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<object>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.headSynchronizerEventReceiveByCode(code, body, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['IdentitySourceEventReceiveApi.headSynchronizerEventReceiveByCode']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @param {string} code
         * @param {string} [body]
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async optionsSynchronizerEventReceiveByCode(code: string, body?: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<object>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.optionsSynchronizerEventReceiveByCode(code, body, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['IdentitySourceEventReceiveApi.optionsSynchronizerEventReceiveByCode']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @param {string} code
         * @param {string} [body]
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async patchSynchronizerEventReceiveByCode(code: string, body?: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<object>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.patchSynchronizerEventReceiveByCode(code, body, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['IdentitySourceEventReceiveApi.patchSynchronizerEventReceiveByCode']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @param {string} code
         * @param {string} [body]
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async postSynchronizerEventReceiveByCode(code: string, body?: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<object>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.postSynchronizerEventReceiveByCode(code, body, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['IdentitySourceEventReceiveApi.postSynchronizerEventReceiveByCode']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @param {string} code
         * @param {string} [body]
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async putSynchronizerEventReceiveByCode(code: string, body?: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<object>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.putSynchronizerEventReceiveByCode(code, body, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['IdentitySourceEventReceiveApi.putSynchronizerEventReceiveByCode']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * IdentitySourceEventReceiveApi - factory interface
 */
export const IdentitySourceEventReceiveApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = IdentitySourceEventReceiveApiFp(configuration)
    return {
        /**
         *
         * @param {IdentitySourceEventReceiveApiDeleteSynchronizerEventReceiveByCodeRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        deleteSynchronizerEventReceiveByCode(requestParameters: IdentitySourceEventReceiveApiDeleteSynchronizerEventReceiveByCodeRequest, options?: RawAxiosRequestConfig): AxiosPromise<object> {
            return localVarFp.deleteSynchronizerEventReceiveByCode(requestParameters.code, requestParameters.body, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @param {IdentitySourceEventReceiveApiGetSynchronizerEventReceiveByCodeRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        getSynchronizerEventReceiveByCode(requestParameters: IdentitySourceEventReceiveApiGetSynchronizerEventReceiveByCodeRequest, options?: RawAxiosRequestConfig): AxiosPromise<object> {
            return localVarFp.getSynchronizerEventReceiveByCode(requestParameters.code, requestParameters.body, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @param {IdentitySourceEventReceiveApiHeadSynchronizerEventReceiveByCodeRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        headSynchronizerEventReceiveByCode(requestParameters: IdentitySourceEventReceiveApiHeadSynchronizerEventReceiveByCodeRequest, options?: RawAxiosRequestConfig): AxiosPromise<object> {
            return localVarFp.headSynchronizerEventReceiveByCode(requestParameters.code, requestParameters.body, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @param {IdentitySourceEventReceiveApiOptionsSynchronizerEventReceiveByCodeRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        optionsSynchronizerEventReceiveByCode(requestParameters: IdentitySourceEventReceiveApiOptionsSynchronizerEventReceiveByCodeRequest, options?: RawAxiosRequestConfig): AxiosPromise<object> {
            return localVarFp.optionsSynchronizerEventReceiveByCode(requestParameters.code, requestParameters.body, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @param {IdentitySourceEventReceiveApiPatchSynchronizerEventReceiveByCodeRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        patchSynchronizerEventReceiveByCode(requestParameters: IdentitySourceEventReceiveApiPatchSynchronizerEventReceiveByCodeRequest, options?: RawAxiosRequestConfig): AxiosPromise<object> {
            return localVarFp.patchSynchronizerEventReceiveByCode(requestParameters.code, requestParameters.body, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @param {IdentitySourceEventReceiveApiPostSynchronizerEventReceiveByCodeRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        postSynchronizerEventReceiveByCode(requestParameters: IdentitySourceEventReceiveApiPostSynchronizerEventReceiveByCodeRequest, options?: RawAxiosRequestConfig): AxiosPromise<object> {
            return localVarFp.postSynchronizerEventReceiveByCode(requestParameters.code, requestParameters.body, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @param {IdentitySourceEventReceiveApiPutSynchronizerEventReceiveByCodeRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        putSynchronizerEventReceiveByCode(requestParameters: IdentitySourceEventReceiveApiPutSynchronizerEventReceiveByCodeRequest, options?: RawAxiosRequestConfig): AxiosPromise<object> {
            return localVarFp.putSynchronizerEventReceiveByCode(requestParameters.code, requestParameters.body, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for deleteSynchronizerEventReceiveByCode operation in IdentitySourceEventReceiveApi.
 */
export interface IdentitySourceEventReceiveApiDeleteSynchronizerEventReceiveByCodeRequest {
    readonly code: string

    readonly body?: string
}

/**
 * Request parameters for getSynchronizerEventReceiveByCode operation in IdentitySourceEventReceiveApi.
 */
export interface IdentitySourceEventReceiveApiGetSynchronizerEventReceiveByCodeRequest {
    readonly code: string

    readonly body: string
}

/**
 * Request parameters for headSynchronizerEventReceiveByCode operation in IdentitySourceEventReceiveApi.
 */
export interface IdentitySourceEventReceiveApiHeadSynchronizerEventReceiveByCodeRequest {
    readonly code: string

    readonly body?: string
}

/**
 * Request parameters for optionsSynchronizerEventReceiveByCode operation in IdentitySourceEventReceiveApi.
 */
export interface IdentitySourceEventReceiveApiOptionsSynchronizerEventReceiveByCodeRequest {
    readonly code: string

    readonly body?: string
}

/**
 * Request parameters for patchSynchronizerEventReceiveByCode operation in IdentitySourceEventReceiveApi.
 */
export interface IdentitySourceEventReceiveApiPatchSynchronizerEventReceiveByCodeRequest {
    readonly code: string

    readonly body?: string
}

/**
 * Request parameters for postSynchronizerEventReceiveByCode operation in IdentitySourceEventReceiveApi.
 */
export interface IdentitySourceEventReceiveApiPostSynchronizerEventReceiveByCodeRequest {
    readonly code: string

    readonly body?: string
}

/**
 * Request parameters for putSynchronizerEventReceiveByCode operation in IdentitySourceEventReceiveApi.
 */
export interface IdentitySourceEventReceiveApiPutSynchronizerEventReceiveByCodeRequest {
    readonly code: string

    readonly body?: string
}

/**
 * IdentitySourceEventReceiveApi - object-oriented interface
 */
export class IdentitySourceEventReceiveApi extends BaseAPI {
    /**
     *
     * @param {IdentitySourceEventReceiveApiDeleteSynchronizerEventReceiveByCodeRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public deleteSynchronizerEventReceiveByCode(requestParameters: IdentitySourceEventReceiveApiDeleteSynchronizerEventReceiveByCodeRequest, options?: RawAxiosRequestConfig) {
        return IdentitySourceEventReceiveApiFp(this.configuration).deleteSynchronizerEventReceiveByCode(requestParameters.code, requestParameters.body, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @param {IdentitySourceEventReceiveApiGetSynchronizerEventReceiveByCodeRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public getSynchronizerEventReceiveByCode(requestParameters: IdentitySourceEventReceiveApiGetSynchronizerEventReceiveByCodeRequest, options?: RawAxiosRequestConfig) {
        return IdentitySourceEventReceiveApiFp(this.configuration).getSynchronizerEventReceiveByCode(requestParameters.code, requestParameters.body, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @param {IdentitySourceEventReceiveApiHeadSynchronizerEventReceiveByCodeRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public headSynchronizerEventReceiveByCode(requestParameters: IdentitySourceEventReceiveApiHeadSynchronizerEventReceiveByCodeRequest, options?: RawAxiosRequestConfig) {
        return IdentitySourceEventReceiveApiFp(this.configuration).headSynchronizerEventReceiveByCode(requestParameters.code, requestParameters.body, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @param {IdentitySourceEventReceiveApiOptionsSynchronizerEventReceiveByCodeRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public optionsSynchronizerEventReceiveByCode(requestParameters: IdentitySourceEventReceiveApiOptionsSynchronizerEventReceiveByCodeRequest, options?: RawAxiosRequestConfig) {
        return IdentitySourceEventReceiveApiFp(this.configuration).optionsSynchronizerEventReceiveByCode(requestParameters.code, requestParameters.body, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @param {IdentitySourceEventReceiveApiPatchSynchronizerEventReceiveByCodeRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public patchSynchronizerEventReceiveByCode(requestParameters: IdentitySourceEventReceiveApiPatchSynchronizerEventReceiveByCodeRequest, options?: RawAxiosRequestConfig) {
        return IdentitySourceEventReceiveApiFp(this.configuration).patchSynchronizerEventReceiveByCode(requestParameters.code, requestParameters.body, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @param {IdentitySourceEventReceiveApiPostSynchronizerEventReceiveByCodeRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public postSynchronizerEventReceiveByCode(requestParameters: IdentitySourceEventReceiveApiPostSynchronizerEventReceiveByCodeRequest, options?: RawAxiosRequestConfig) {
        return IdentitySourceEventReceiveApiFp(this.configuration).postSynchronizerEventReceiveByCode(requestParameters.code, requestParameters.body, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @param {IdentitySourceEventReceiveApiPutSynchronizerEventReceiveByCodeRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public putSynchronizerEventReceiveByCode(requestParameters: IdentitySourceEventReceiveApiPutSynchronizerEventReceiveByCodeRequest, options?: RawAxiosRequestConfig) {
        return IdentitySourceEventReceiveApiFp(this.configuration).putSynchronizerEventReceiveByCode(requestParameters.code, requestParameters.body, options).then((request) => request(this.axios, this.basePath));
    }
}
