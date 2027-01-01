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
import type { ApiRestResultCustomFieldResult } from '../models';
// @ts-ignore
import type { ApiRestResultPageCustomFieldResult } from '../models';
// @ts-ignore
import type { CustomFieldCreateParam } from '../models';
// @ts-ignore
import type { CustomFieldUpdateParam } from '../models';
/**
 * CustomFieldApi - axios parameter creator
 */
export const CustomFieldApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary Get custom field list
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {MgtCustomFieldGetCustomFieldListScopeEnum} [scope] Scope
         * @param {boolean} [enabled] Enabled state
         * @param {string} [keyword] Keyword
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtCustomFieldGetCustomFieldList: async (current?: number, pageSize?: number, scope?: MgtCustomFieldGetCustomFieldListScopeEnum, enabled?: boolean, keyword?: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/custom_field/list`;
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

            if (scope !== undefined) {
                localVarQueryParameter['scope'] = scope;
            }

            if (enabled !== undefined) {
                localVarQueryParameter['enabled'] = enabled;
            }

            if (keyword !== undefined) {
                localVarQueryParameter['keyword'] = keyword;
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
         * @summary Get custom field details
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtCustomFieldGetCustomField: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtCustomFieldGetCustomField', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/custom_field/get/{id}`
                .replace('{id}', encodeURIComponent(String(id)));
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
         * @summary Create custom field
         * @param {CustomFieldCreateParam} customFieldCreateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtCustomFieldCreateCustomField: async (customFieldCreateParam: CustomFieldCreateParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'customFieldCreateParam' is not null or undefined
            assertParamExists('mgtCustomFieldCreateCustomField', 'customFieldCreateParam', customFieldCreateParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/custom_field/create`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(customFieldCreateParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Update custom field
         * @param {CustomFieldUpdateParam} customFieldUpdateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtCustomFieldUpdateCustomField: async (customFieldUpdateParam: CustomFieldUpdateParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'customFieldUpdateParam' is not null or undefined
            assertParamExists('mgtCustomFieldUpdateCustomField', 'customFieldUpdateParam', customFieldUpdateParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/custom_field/update`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(customFieldUpdateParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Delete custom field
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtCustomFieldDeleteCustomField: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtCustomFieldDeleteCustomField', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/custom_field/delete/{id}`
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
         * @summary Enable custom field
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtCustomFieldEnableCustomField: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtCustomFieldEnableCustomField', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/custom_field/enable/{id}`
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
         * @summary Disable custom field
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtCustomFieldDisableCustomField: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtCustomFieldDisableCustomField', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/custom_field/disable/{id}`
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
    }
};

/**
 * CustomFieldApi - functional programming interface
 */
export const CustomFieldApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = CustomFieldApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary Get custom field list
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {MgtCustomFieldGetCustomFieldListScopeEnum} [scope] Scope
         * @param {boolean} [enabled] Enabled state
         * @param {string} [keyword] Keyword
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtCustomFieldGetCustomFieldList(current?: number, pageSize?: number, scope?: MgtCustomFieldGetCustomFieldListScopeEnum, enabled?: boolean, keyword?: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultPageCustomFieldResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtCustomFieldGetCustomFieldList(current, pageSize, scope, enabled, keyword, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['CustomFieldApi.mgtCustomFieldGetCustomFieldList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get custom field details
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtCustomFieldGetCustomField(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultCustomFieldResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtCustomFieldGetCustomField(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['CustomFieldApi.mgtCustomFieldGetCustomField']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Create custom field
         * @param {CustomFieldCreateParam} customFieldCreateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtCustomFieldCreateCustomField(customFieldCreateParam: CustomFieldCreateParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtCustomFieldCreateCustomField(customFieldCreateParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['CustomFieldApi.mgtCustomFieldCreateCustomField']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Update custom field
         * @param {CustomFieldUpdateParam} customFieldUpdateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtCustomFieldUpdateCustomField(customFieldUpdateParam: CustomFieldUpdateParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtCustomFieldUpdateCustomField(customFieldUpdateParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['CustomFieldApi.mgtCustomFieldUpdateCustomField']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Delete custom field
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtCustomFieldDeleteCustomField(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtCustomFieldDeleteCustomField(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['CustomFieldApi.mgtCustomFieldDeleteCustomField']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Enable custom field
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtCustomFieldEnableCustomField(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtCustomFieldEnableCustomField(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['CustomFieldApi.mgtCustomFieldEnableCustomField']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Disable custom field
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtCustomFieldDisableCustomField(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtCustomFieldDisableCustomField(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['CustomFieldApi.mgtCustomFieldDisableCustomField']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * CustomFieldApi - factory interface
 */
export const CustomFieldApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = CustomFieldApiFp(configuration)
    return {
        /**
         *
         * @summary Get custom field list
         * @param {CustomFieldApiMgtCustomFieldGetCustomFieldListRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtCustomFieldGetCustomFieldList(requestParameters: CustomFieldApiMgtCustomFieldGetCustomFieldListRequest = {}, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultPageCustomFieldResult> {
            return localVarFp.mgtCustomFieldGetCustomFieldList(requestParameters.current, requestParameters.pageSize, requestParameters.scope, requestParameters.enabled, requestParameters.keyword, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get custom field details
         * @param {CustomFieldApiMgtCustomFieldGetCustomFieldRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtCustomFieldGetCustomField(requestParameters: CustomFieldApiMgtCustomFieldGetCustomFieldRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultCustomFieldResult> {
            return localVarFp.mgtCustomFieldGetCustomField(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Create custom field
         * @param {CustomFieldApiMgtCustomFieldCreateCustomFieldRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtCustomFieldCreateCustomField(requestParameters: CustomFieldApiMgtCustomFieldCreateCustomFieldRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtCustomFieldCreateCustomField(requestParameters.customFieldCreateParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Update custom field
         * @param {CustomFieldApiMgtCustomFieldUpdateCustomFieldRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtCustomFieldUpdateCustomField(requestParameters: CustomFieldApiMgtCustomFieldUpdateCustomFieldRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtCustomFieldUpdateCustomField(requestParameters.customFieldUpdateParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Delete custom field
         * @param {CustomFieldApiMgtCustomFieldDeleteCustomFieldRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtCustomFieldDeleteCustomField(requestParameters: CustomFieldApiMgtCustomFieldDeleteCustomFieldRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtCustomFieldDeleteCustomField(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Enable custom field
         * @param {CustomFieldApiMgtCustomFieldEnableCustomFieldRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtCustomFieldEnableCustomField(requestParameters: CustomFieldApiMgtCustomFieldEnableCustomFieldRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtCustomFieldEnableCustomField(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Disable custom field
         * @param {CustomFieldApiMgtCustomFieldDisableCustomFieldRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtCustomFieldDisableCustomField(requestParameters: CustomFieldApiMgtCustomFieldDisableCustomFieldRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtCustomFieldDisableCustomField(requestParameters.id, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for mgtCustomFieldGetCustomFieldList operation in CustomFieldApi.
 */
export interface CustomFieldApiMgtCustomFieldGetCustomFieldListRequest {
    /**
     * Current page, defaults to the first page
     */
    readonly current?: number

    /**
     * Page size, defaults to ten
     */
    readonly pageSize?: number

    /**
     * Scope
     */
    readonly scope?: MgtCustomFieldGetCustomFieldListScopeEnum

    /**
     * Enabled state
     */
    readonly enabled?: boolean

    /**
     * Keyword
     */
    readonly keyword?: string
}

/**
 * Request parameters for mgtCustomFieldGetCustomField operation in CustomFieldApi.
 */
export interface CustomFieldApiMgtCustomFieldGetCustomFieldRequest {
    readonly id: string
}

/**
 * Request parameters for mgtCustomFieldCreateCustomField operation in CustomFieldApi.
 */
export interface CustomFieldApiMgtCustomFieldCreateCustomFieldRequest {
    readonly customFieldCreateParam: CustomFieldCreateParam
}

/**
 * Request parameters for mgtCustomFieldUpdateCustomField operation in CustomFieldApi.
 */
export interface CustomFieldApiMgtCustomFieldUpdateCustomFieldRequest {
    readonly customFieldUpdateParam: CustomFieldUpdateParam
}

/**
 * Request parameters for mgtCustomFieldDeleteCustomField operation in CustomFieldApi.
 */
export interface CustomFieldApiMgtCustomFieldDeleteCustomFieldRequest {
    readonly id: string
}

/**
 * Request parameters for mgtCustomFieldEnableCustomField operation in CustomFieldApi.
 */
export interface CustomFieldApiMgtCustomFieldEnableCustomFieldRequest {
    readonly id: string
}

/**
 * Request parameters for mgtCustomFieldDisableCustomField operation in CustomFieldApi.
 */
export interface CustomFieldApiMgtCustomFieldDisableCustomFieldRequest {
    readonly id: string
}

/**
 * CustomFieldApi - object-oriented interface
 */
export class CustomFieldApi extends BaseAPI {
    /**
     *
     * @summary Get custom field list
     * @param {CustomFieldApiMgtCustomFieldGetCustomFieldListRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtCustomFieldGetCustomFieldList(requestParameters: CustomFieldApiMgtCustomFieldGetCustomFieldListRequest = {}, options?: RawAxiosRequestConfig) {
        return CustomFieldApiFp(this.configuration).mgtCustomFieldGetCustomFieldList(requestParameters.current, requestParameters.pageSize, requestParameters.scope, requestParameters.enabled, requestParameters.keyword, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get custom field details
     * @param {CustomFieldApiMgtCustomFieldGetCustomFieldRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtCustomFieldGetCustomField(requestParameters: CustomFieldApiMgtCustomFieldGetCustomFieldRequest, options?: RawAxiosRequestConfig) {
        return CustomFieldApiFp(this.configuration).mgtCustomFieldGetCustomField(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Create custom field
     * @param {CustomFieldApiMgtCustomFieldCreateCustomFieldRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtCustomFieldCreateCustomField(requestParameters: CustomFieldApiMgtCustomFieldCreateCustomFieldRequest, options?: RawAxiosRequestConfig) {
        return CustomFieldApiFp(this.configuration).mgtCustomFieldCreateCustomField(requestParameters.customFieldCreateParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Update custom field
     * @param {CustomFieldApiMgtCustomFieldUpdateCustomFieldRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtCustomFieldUpdateCustomField(requestParameters: CustomFieldApiMgtCustomFieldUpdateCustomFieldRequest, options?: RawAxiosRequestConfig) {
        return CustomFieldApiFp(this.configuration).mgtCustomFieldUpdateCustomField(requestParameters.customFieldUpdateParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Delete custom field
     * @param {CustomFieldApiMgtCustomFieldDeleteCustomFieldRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtCustomFieldDeleteCustomField(requestParameters: CustomFieldApiMgtCustomFieldDeleteCustomFieldRequest, options?: RawAxiosRequestConfig) {
        return CustomFieldApiFp(this.configuration).mgtCustomFieldDeleteCustomField(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Enable custom field
     * @param {CustomFieldApiMgtCustomFieldEnableCustomFieldRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtCustomFieldEnableCustomField(requestParameters: CustomFieldApiMgtCustomFieldEnableCustomFieldRequest, options?: RawAxiosRequestConfig) {
        return CustomFieldApiFp(this.configuration).mgtCustomFieldEnableCustomField(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Disable custom field
     * @param {CustomFieldApiMgtCustomFieldDisableCustomFieldRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtCustomFieldDisableCustomField(requestParameters: CustomFieldApiMgtCustomFieldDisableCustomFieldRequest, options?: RawAxiosRequestConfig) {
        return CustomFieldApiFp(this.configuration).mgtCustomFieldDisableCustomField(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }
}

export const MgtCustomFieldGetCustomFieldListScopeEnum = {
    User: 'USER',
    Organization: 'ORGANIZATION',
} as const;
export type MgtCustomFieldGetCustomFieldListScopeEnum = typeof MgtCustomFieldGetCustomFieldListScopeEnum[keyof typeof MgtCustomFieldGetCustomFieldListScopeEnum];
