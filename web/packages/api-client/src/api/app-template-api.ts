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
import type { ApiRestResultListAppTemplateResult } from '../models';
// @ts-ignore
import type { ApiRestResultObject } from '../models';
/**
 * AppTemplateApi - axios parameter creator
 */
export const AppTemplateApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary Template form schema
         * @param {string} code Template code
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppTemplateGetAppTemplateFormSchema: async (code: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'code' is not null or undefined
            assertParamExists('mgtAppTemplateGetAppTemplateFormSchema', 'code', code)
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/template/form_schema`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            if (code !== undefined) {
                localVarQueryParameter['code'] = code;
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
         * @summary Template list
         * @param {string} [name]
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppTemplateGetAppTemplateList: async (name?: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/template/list`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            if (name !== undefined) {
                localVarQueryParameter['name'] = name;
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
 * AppTemplateApi - functional programming interface
 */
export const AppTemplateApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = AppTemplateApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary Template form schema
         * @param {string} code Template code
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAppTemplateGetAppTemplateFormSchema(code: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultObject>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAppTemplateGetAppTemplateFormSchema(code, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppTemplateApi.mgtAppTemplateGetAppTemplateFormSchema']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Template list
         * @param {string} [name]
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAppTemplateGetAppTemplateList(name?: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultListAppTemplateResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAppTemplateGetAppTemplateList(name, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppTemplateApi.mgtAppTemplateGetAppTemplateList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * AppTemplateApi - factory interface
 */
export const AppTemplateApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = AppTemplateApiFp(configuration)
    return {
        /**
         *
         * @summary Template form schema
         * @param {AppTemplateApiMgtAppTemplateGetAppTemplateFormSchemaRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppTemplateGetAppTemplateFormSchema(requestParameters: AppTemplateApiMgtAppTemplateGetAppTemplateFormSchemaRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultObject> {
            return localVarFp.mgtAppTemplateGetAppTemplateFormSchema(requestParameters.code, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Template list
         * @param {AppTemplateApiMgtAppTemplateGetAppTemplateListRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppTemplateGetAppTemplateList(requestParameters: AppTemplateApiMgtAppTemplateGetAppTemplateListRequest = {}, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultListAppTemplateResult> {
            return localVarFp.mgtAppTemplateGetAppTemplateList(requestParameters.name, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for mgtAppTemplateGetAppTemplateFormSchema operation in AppTemplateApi.
 */
export interface AppTemplateApiMgtAppTemplateGetAppTemplateFormSchemaRequest {
    /**
     * Template code
     */
    readonly code: string
}

/**
 * Request parameters for mgtAppTemplateGetAppTemplateList operation in AppTemplateApi.
 */
export interface AppTemplateApiMgtAppTemplateGetAppTemplateListRequest {
    readonly name?: string
}

/**
 * AppTemplateApi - object-oriented interface
 */
export class AppTemplateApi extends BaseAPI {
    /**
     *
     * @summary Template form schema
     * @param {AppTemplateApiMgtAppTemplateGetAppTemplateFormSchemaRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAppTemplateGetAppTemplateFormSchema(requestParameters: AppTemplateApiMgtAppTemplateGetAppTemplateFormSchemaRequest, options?: RawAxiosRequestConfig) {
        return AppTemplateApiFp(this.configuration).mgtAppTemplateGetAppTemplateFormSchema(requestParameters.code, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Template list
     * @param {AppTemplateApiMgtAppTemplateGetAppTemplateListRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAppTemplateGetAppTemplateList(requestParameters: AppTemplateApiMgtAppTemplateGetAppTemplateListRequest = {}, options?: RawAxiosRequestConfig) {
        return AppTemplateApiFp(this.configuration).mgtAppTemplateGetAppTemplateList(requestParameters.name, options).then((request) => request(this.axios, this.basePath));
    }
}
