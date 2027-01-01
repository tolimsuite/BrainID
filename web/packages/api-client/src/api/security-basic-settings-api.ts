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
import type { ApiRestResultSecurityBasicConfigResult } from '../models';
// @ts-ignore
import type { SecurityBasicSaveParam } from '../models';
/**
 * SecurityBasicSettingsApi - axios parameter creator
 */
export const SecurityBasicSettingsApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary Get basic configuration
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSecurityBasicGetBasicConfig: async (options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/security/basic/config`;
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
         * @summary Save basic configuration
         * @param {SecurityBasicSaveParam} securityBasicSaveParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSecurityBasicSave: async (securityBasicSaveParam: SecurityBasicSaveParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'securityBasicSaveParam' is not null or undefined
            assertParamExists('mgtSecurityBasicSave', 'securityBasicSaveParam', securityBasicSaveParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/security/basic/save`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(securityBasicSaveParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
    }
};

/**
 * SecurityBasicSettingsApi - functional programming interface
 */
export const SecurityBasicSettingsApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = SecurityBasicSettingsApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary Get basic configuration
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtSecurityBasicGetBasicConfig(options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultSecurityBasicConfigResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtSecurityBasicGetBasicConfig(options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SecurityBasicSettingsApi.mgtSecurityBasicGetBasicConfig']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Save basic configuration
         * @param {SecurityBasicSaveParam} securityBasicSaveParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtSecurityBasicSave(securityBasicSaveParam: SecurityBasicSaveParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtSecurityBasicSave(securityBasicSaveParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SecurityBasicSettingsApi.mgtSecurityBasicSave']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * SecurityBasicSettingsApi - factory interface
 */
export const SecurityBasicSettingsApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = SecurityBasicSettingsApiFp(configuration)
    return {
        /**
         *
         * @summary Get basic configuration
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSecurityBasicGetBasicConfig(options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultSecurityBasicConfigResult> {
            return localVarFp.mgtSecurityBasicGetBasicConfig(options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Save basic configuration
         * @param {SecurityBasicSettingsApiMgtSecurityBasicSaveRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSecurityBasicSave(requestParameters: SecurityBasicSettingsApiMgtSecurityBasicSaveRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtSecurityBasicSave(requestParameters.securityBasicSaveParam, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for mgtSecurityBasicSave operation in SecurityBasicSettingsApi.
 */
export interface SecurityBasicSettingsApiMgtSecurityBasicSaveRequest {
    readonly securityBasicSaveParam: SecurityBasicSaveParam
}

/**
 * SecurityBasicSettingsApi - object-oriented interface
 */
export class SecurityBasicSettingsApi extends BaseAPI {
    /**
     *
     * @summary Get basic configuration
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtSecurityBasicGetBasicConfig(options?: RawAxiosRequestConfig) {
        return SecurityBasicSettingsApiFp(this.configuration).mgtSecurityBasicGetBasicConfig(options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Save basic configuration
     * @param {SecurityBasicSettingsApiMgtSecurityBasicSaveRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtSecurityBasicSave(requestParameters: SecurityBasicSettingsApiMgtSecurityBasicSaveRequest, options?: RawAxiosRequestConfig) {
        return SecurityBasicSettingsApiFp(this.configuration).mgtSecurityBasicSave(requestParameters.securityBasicSaveParam, options).then((request) => request(this.axios, this.basePath));
    }
}
