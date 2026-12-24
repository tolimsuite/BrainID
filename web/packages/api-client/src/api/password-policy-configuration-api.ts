/* tslint:disable */
/* eslint-disable */
/**
 * BrainID
 * BrainID identity and authorization API
 *
 * The version of the OpenAPI document: 0.1.10-ga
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
import type { ApiRestResultListWeakPasswordLibListResult } from '../models';
// @ts-ignore
import type { ApiRestResultPasswordPolicyConfigResult } from '../models';
// @ts-ignore
import type { PasswordPolicySaveParam } from '../models';
/**
 * PasswordPolicyConfigurationApi - axios parameter creator
 */
export const PasswordPolicyConfigurationApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary Get password policy
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSecurityPasswordPolicyConfig: async (options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/security/password_policy/config`;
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
         * @summary Get system weak password library
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSecurityPasswordPolicyGetWeakPasswordLibList: async (options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/security/password_policy/weak_password_lib`;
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
         * @summary Save password policy
         * @param {PasswordPolicySaveParam} passwordPolicySaveParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSecurityPasswordPolicySave: async (passwordPolicySaveParam: PasswordPolicySaveParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'passwordPolicySaveParam' is not null or undefined
            assertParamExists('mgtSecurityPasswordPolicySave', 'passwordPolicySaveParam', passwordPolicySaveParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/security/password_policy/save`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(passwordPolicySaveParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
    }
};

/**
 * PasswordPolicyConfigurationApi - functional programming interface
 */
export const PasswordPolicyConfigurationApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = PasswordPolicyConfigurationApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary Get password policy
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtSecurityPasswordPolicyConfig(options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultPasswordPolicyConfigResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtSecurityPasswordPolicyConfig(options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['PasswordPolicyConfigurationApi.mgtSecurityPasswordPolicyConfig']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get system weak password library
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtSecurityPasswordPolicyGetWeakPasswordLibList(options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultListWeakPasswordLibListResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtSecurityPasswordPolicyGetWeakPasswordLibList(options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['PasswordPolicyConfigurationApi.mgtSecurityPasswordPolicyGetWeakPasswordLibList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Save password policy
         * @param {PasswordPolicySaveParam} passwordPolicySaveParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtSecurityPasswordPolicySave(passwordPolicySaveParam: PasswordPolicySaveParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtSecurityPasswordPolicySave(passwordPolicySaveParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['PasswordPolicyConfigurationApi.mgtSecurityPasswordPolicySave']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * PasswordPolicyConfigurationApi - factory interface
 */
export const PasswordPolicyConfigurationApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = PasswordPolicyConfigurationApiFp(configuration)
    return {
        /**
         *
         * @summary Get password policy
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSecurityPasswordPolicyConfig(options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultPasswordPolicyConfigResult> {
            return localVarFp.mgtSecurityPasswordPolicyConfig(options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get system weak password library
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSecurityPasswordPolicyGetWeakPasswordLibList(options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultListWeakPasswordLibListResult> {
            return localVarFp.mgtSecurityPasswordPolicyGetWeakPasswordLibList(options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Save password policy
         * @param {PasswordPolicyConfigurationApiMgtSecurityPasswordPolicySaveRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSecurityPasswordPolicySave(requestParameters: PasswordPolicyConfigurationApiMgtSecurityPasswordPolicySaveRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtSecurityPasswordPolicySave(requestParameters.passwordPolicySaveParam, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for mgtSecurityPasswordPolicySave operation in PasswordPolicyConfigurationApi.
 */
export interface PasswordPolicyConfigurationApiMgtSecurityPasswordPolicySaveRequest {
    readonly passwordPolicySaveParam: PasswordPolicySaveParam
}

/**
 * PasswordPolicyConfigurationApi - object-oriented interface
 */
export class PasswordPolicyConfigurationApi extends BaseAPI {
    /**
     *
     * @summary Get password policy
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtSecurityPasswordPolicyConfig(options?: RawAxiosRequestConfig) {
        return PasswordPolicyConfigurationApiFp(this.configuration).mgtSecurityPasswordPolicyConfig(options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get system weak password library
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtSecurityPasswordPolicyGetWeakPasswordLibList(options?: RawAxiosRequestConfig) {
        return PasswordPolicyConfigurationApiFp(this.configuration).mgtSecurityPasswordPolicyGetWeakPasswordLibList(options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Save password policy
     * @param {PasswordPolicyConfigurationApiMgtSecurityPasswordPolicySaveRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtSecurityPasswordPolicySave(requestParameters: PasswordPolicyConfigurationApiMgtSecurityPasswordPolicySaveRequest, options?: RawAxiosRequestConfig) {
        return PasswordPolicyConfigurationApiFp(this.configuration).mgtSecurityPasswordPolicySave(requestParameters.passwordPolicySaveParam, options).then((request) => request(this.axios, this.basePath));
    }
}
