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
import type { ApiRestResultListWeakPasswordLibListResult } from '../models';
// @ts-ignore
import type { ApiRestResultPagePasswordPolicyResult } from '../models';
// @ts-ignore
import type { ApiRestResultPasswordPolicyConfigResult } from '../models';
// @ts-ignore
import type { ApiRestResultPasswordPolicyResult } from '../models';
// @ts-ignore
import type { ApiRestResultString } from '../models';
// @ts-ignore
import type { PasswordPolicySaveParam } from '../models';
// @ts-ignore
import type { PasswordPolicySortParam } from '../models';
// @ts-ignore
import type { PasswordPolicyUpsertParam } from '../models';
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
         * @summary Get password policy
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSecurityPasswordPolicyGetPasswordPolicy: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtSecurityPasswordPolicyGetPasswordPolicy', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/security/password_policy/get/{id}`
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
         * @summary List password policies
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {string} [name] Policy name
         * @param {boolean} [enabled] Enabled state
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSecurityPasswordPolicyListPasswordPolicies: async (current?: number, pageSize?: number, name?: string, enabled?: boolean, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/security/password_policy/list`;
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

            if (name !== undefined) {
                localVarQueryParameter['name'] = name;
            }

            if (enabled !== undefined) {
                localVarQueryParameter['enabled'] = enabled;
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
         * @summary Create password policy
         * @param {PasswordPolicyUpsertParam} passwordPolicyUpsertParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSecurityPasswordPolicyCreatePasswordPolicy: async (passwordPolicyUpsertParam: PasswordPolicyUpsertParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'passwordPolicyUpsertParam' is not null or undefined
            assertParamExists('mgtSecurityPasswordPolicyCreatePasswordPolicy', 'passwordPolicyUpsertParam', passwordPolicyUpsertParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/security/password_policy/create`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(passwordPolicyUpsertParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Update password policy
         * @param {string} id
         * @param {PasswordPolicyUpsertParam} passwordPolicyUpsertParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSecurityPasswordPolicyUpdatePasswordPolicy: async (id: string, passwordPolicyUpsertParam: PasswordPolicyUpsertParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtSecurityPasswordPolicyUpdatePasswordPolicy', 'id', id)
            // verify required parameter 'passwordPolicyUpsertParam' is not null or undefined
            assertParamExists('mgtSecurityPasswordPolicyUpdatePasswordPolicy', 'passwordPolicyUpsertParam', passwordPolicyUpsertParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/security/password_policy/update/{id}`
                .replace('{id}', encodeURIComponent(String(id)));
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
            localVarRequestOptions.data = serializeDataIfNeeded(passwordPolicyUpsertParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Delete password policy
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSecurityPasswordPolicyDeletePasswordPolicy: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtSecurityPasswordPolicyDeletePasswordPolicy', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/security/password_policy/delete/{id}`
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
         * @summary Enable password policy
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSecurityPasswordPolicyEnablePasswordPolicy: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtSecurityPasswordPolicyEnablePasswordPolicy', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/security/password_policy/enable/{id}`
                .replace('{id}', encodeURIComponent(String(id)));
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'POST', ...baseOptions, ...options};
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
         * @summary Disable password policy
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSecurityPasswordPolicyDisablePasswordPolicy: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtSecurityPasswordPolicyDisablePasswordPolicy', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/security/password_policy/disable/{id}`
                .replace('{id}', encodeURIComponent(String(id)));
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'POST', ...baseOptions, ...options};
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
         * @summary Sort password policies
         * @param {PasswordPolicySortParam} passwordPolicySortParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSecurityPasswordPolicySortPasswordPolicies: async (passwordPolicySortParam: PasswordPolicySortParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'passwordPolicySortParam' is not null or undefined
            assertParamExists('mgtSecurityPasswordPolicySortPasswordPolicies', 'passwordPolicySortParam', passwordPolicySortParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/security/password_policy/sort`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(passwordPolicySortParam, localVarRequestOptions, configuration)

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
         * @summary Get password policy
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtSecurityPasswordPolicyGetPasswordPolicy(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultPasswordPolicyResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtSecurityPasswordPolicyGetPasswordPolicy(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['PasswordPolicyConfigurationApi.mgtSecurityPasswordPolicyGetPasswordPolicy']?.[localVarOperationServerIndex]?.url;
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
         * @summary List password policies
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {string} [name] Policy name
         * @param {boolean} [enabled] Enabled state
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtSecurityPasswordPolicyListPasswordPolicies(current?: number, pageSize?: number, name?: string, enabled?: boolean, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultPagePasswordPolicyResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtSecurityPasswordPolicyListPasswordPolicies(current, pageSize, name, enabled, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['PasswordPolicyConfigurationApi.mgtSecurityPasswordPolicyListPasswordPolicies']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Create password policy
         * @param {PasswordPolicyUpsertParam} passwordPolicyUpsertParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtSecurityPasswordPolicyCreatePasswordPolicy(passwordPolicyUpsertParam: PasswordPolicyUpsertParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultString>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtSecurityPasswordPolicyCreatePasswordPolicy(passwordPolicyUpsertParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['PasswordPolicyConfigurationApi.mgtSecurityPasswordPolicyCreatePasswordPolicy']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Update password policy
         * @param {string} id
         * @param {PasswordPolicyUpsertParam} passwordPolicyUpsertParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtSecurityPasswordPolicyUpdatePasswordPolicy(id: string, passwordPolicyUpsertParam: PasswordPolicyUpsertParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtSecurityPasswordPolicyUpdatePasswordPolicy(id, passwordPolicyUpsertParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['PasswordPolicyConfigurationApi.mgtSecurityPasswordPolicyUpdatePasswordPolicy']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Delete password policy
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtSecurityPasswordPolicyDeletePasswordPolicy(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtSecurityPasswordPolicyDeletePasswordPolicy(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['PasswordPolicyConfigurationApi.mgtSecurityPasswordPolicyDeletePasswordPolicy']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Enable password policy
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtSecurityPasswordPolicyEnablePasswordPolicy(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtSecurityPasswordPolicyEnablePasswordPolicy(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['PasswordPolicyConfigurationApi.mgtSecurityPasswordPolicyEnablePasswordPolicy']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Disable password policy
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtSecurityPasswordPolicyDisablePasswordPolicy(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtSecurityPasswordPolicyDisablePasswordPolicy(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['PasswordPolicyConfigurationApi.mgtSecurityPasswordPolicyDisablePasswordPolicy']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Sort password policies
         * @param {PasswordPolicySortParam} passwordPolicySortParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtSecurityPasswordPolicySortPasswordPolicies(passwordPolicySortParam: PasswordPolicySortParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtSecurityPasswordPolicySortPasswordPolicies(passwordPolicySortParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['PasswordPolicyConfigurationApi.mgtSecurityPasswordPolicySortPasswordPolicies']?.[localVarOperationServerIndex]?.url;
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
         * @summary Get password policy
         * @param {PasswordPolicyConfigurationApiMgtSecurityPasswordPolicyGetPasswordPolicyRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSecurityPasswordPolicyGetPasswordPolicy(requestParameters: PasswordPolicyConfigurationApiMgtSecurityPasswordPolicyGetPasswordPolicyRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultPasswordPolicyResult> {
            return localVarFp.mgtSecurityPasswordPolicyGetPasswordPolicy(requestParameters.id, options).then((request) => request(axios, basePath));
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
         * @summary List password policies
         * @param {PasswordPolicyConfigurationApiMgtSecurityPasswordPolicyListPasswordPoliciesRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSecurityPasswordPolicyListPasswordPolicies(requestParameters: PasswordPolicyConfigurationApiMgtSecurityPasswordPolicyListPasswordPoliciesRequest = {}, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultPagePasswordPolicyResult> {
            return localVarFp.mgtSecurityPasswordPolicyListPasswordPolicies(requestParameters.current, requestParameters.pageSize, requestParameters.name, requestParameters.enabled, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Create password policy
         * @param {PasswordPolicyConfigurationApiMgtSecurityPasswordPolicyCreatePasswordPolicyRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSecurityPasswordPolicyCreatePasswordPolicy(requestParameters: PasswordPolicyConfigurationApiMgtSecurityPasswordPolicyCreatePasswordPolicyRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultString> {
            return localVarFp.mgtSecurityPasswordPolicyCreatePasswordPolicy(requestParameters.passwordPolicyUpsertParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Update password policy
         * @param {PasswordPolicyConfigurationApiMgtSecurityPasswordPolicyUpdatePasswordPolicyRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSecurityPasswordPolicyUpdatePasswordPolicy(requestParameters: PasswordPolicyConfigurationApiMgtSecurityPasswordPolicyUpdatePasswordPolicyRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtSecurityPasswordPolicyUpdatePasswordPolicy(requestParameters.id, requestParameters.passwordPolicyUpsertParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Delete password policy
         * @param {PasswordPolicyConfigurationApiMgtSecurityPasswordPolicyDeletePasswordPolicyRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSecurityPasswordPolicyDeletePasswordPolicy(requestParameters: PasswordPolicyConfigurationApiMgtSecurityPasswordPolicyDeletePasswordPolicyRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtSecurityPasswordPolicyDeletePasswordPolicy(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Enable password policy
         * @param {PasswordPolicyConfigurationApiMgtSecurityPasswordPolicyEnablePasswordPolicyRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSecurityPasswordPolicyEnablePasswordPolicy(requestParameters: PasswordPolicyConfigurationApiMgtSecurityPasswordPolicyEnablePasswordPolicyRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtSecurityPasswordPolicyEnablePasswordPolicy(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Disable password policy
         * @param {PasswordPolicyConfigurationApiMgtSecurityPasswordPolicyDisablePasswordPolicyRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSecurityPasswordPolicyDisablePasswordPolicy(requestParameters: PasswordPolicyConfigurationApiMgtSecurityPasswordPolicyDisablePasswordPolicyRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtSecurityPasswordPolicyDisablePasswordPolicy(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Sort password policies
         * @param {PasswordPolicyConfigurationApiMgtSecurityPasswordPolicySortPasswordPoliciesRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSecurityPasswordPolicySortPasswordPolicies(requestParameters: PasswordPolicyConfigurationApiMgtSecurityPasswordPolicySortPasswordPoliciesRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtSecurityPasswordPolicySortPasswordPolicies(requestParameters.passwordPolicySortParam, options).then((request) => request(axios, basePath));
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
 * Request parameters for mgtSecurityPasswordPolicyGetPasswordPolicy operation in PasswordPolicyConfigurationApi.
 */
export interface PasswordPolicyConfigurationApiMgtSecurityPasswordPolicyGetPasswordPolicyRequest {
    readonly id: string
}

/**
 * Request parameters for mgtSecurityPasswordPolicyListPasswordPolicies operation in PasswordPolicyConfigurationApi.
 */
export interface PasswordPolicyConfigurationApiMgtSecurityPasswordPolicyListPasswordPoliciesRequest {
    /**
     * Current page, defaults to the first page
     */
    readonly current?: number

    /**
     * Page size, defaults to ten
     */
    readonly pageSize?: number

    /**
     * Policy name
     */
    readonly name?: string

    /**
     * Enabled state
     */
    readonly enabled?: boolean
}

/**
 * Request parameters for mgtSecurityPasswordPolicyCreatePasswordPolicy operation in PasswordPolicyConfigurationApi.
 */
export interface PasswordPolicyConfigurationApiMgtSecurityPasswordPolicyCreatePasswordPolicyRequest {
    readonly passwordPolicyUpsertParam: PasswordPolicyUpsertParam
}

/**
 * Request parameters for mgtSecurityPasswordPolicyUpdatePasswordPolicy operation in PasswordPolicyConfigurationApi.
 */
export interface PasswordPolicyConfigurationApiMgtSecurityPasswordPolicyUpdatePasswordPolicyRequest {
    readonly id: string

    readonly passwordPolicyUpsertParam: PasswordPolicyUpsertParam
}

/**
 * Request parameters for mgtSecurityPasswordPolicyDeletePasswordPolicy operation in PasswordPolicyConfigurationApi.
 */
export interface PasswordPolicyConfigurationApiMgtSecurityPasswordPolicyDeletePasswordPolicyRequest {
    readonly id: string
}

/**
 * Request parameters for mgtSecurityPasswordPolicyEnablePasswordPolicy operation in PasswordPolicyConfigurationApi.
 */
export interface PasswordPolicyConfigurationApiMgtSecurityPasswordPolicyEnablePasswordPolicyRequest {
    readonly id: string
}

/**
 * Request parameters for mgtSecurityPasswordPolicyDisablePasswordPolicy operation in PasswordPolicyConfigurationApi.
 */
export interface PasswordPolicyConfigurationApiMgtSecurityPasswordPolicyDisablePasswordPolicyRequest {
    readonly id: string
}

/**
 * Request parameters for mgtSecurityPasswordPolicySortPasswordPolicies operation in PasswordPolicyConfigurationApi.
 */
export interface PasswordPolicyConfigurationApiMgtSecurityPasswordPolicySortPasswordPoliciesRequest {
    readonly passwordPolicySortParam: PasswordPolicySortParam
}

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
     * @summary Get password policy
     * @param {PasswordPolicyConfigurationApiMgtSecurityPasswordPolicyGetPasswordPolicyRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtSecurityPasswordPolicyGetPasswordPolicy(requestParameters: PasswordPolicyConfigurationApiMgtSecurityPasswordPolicyGetPasswordPolicyRequest, options?: RawAxiosRequestConfig) {
        return PasswordPolicyConfigurationApiFp(this.configuration).mgtSecurityPasswordPolicyGetPasswordPolicy(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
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
     * @summary List password policies
     * @param {PasswordPolicyConfigurationApiMgtSecurityPasswordPolicyListPasswordPoliciesRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtSecurityPasswordPolicyListPasswordPolicies(requestParameters: PasswordPolicyConfigurationApiMgtSecurityPasswordPolicyListPasswordPoliciesRequest = {}, options?: RawAxiosRequestConfig) {
        return PasswordPolicyConfigurationApiFp(this.configuration).mgtSecurityPasswordPolicyListPasswordPolicies(requestParameters.current, requestParameters.pageSize, requestParameters.name, requestParameters.enabled, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Create password policy
     * @param {PasswordPolicyConfigurationApiMgtSecurityPasswordPolicyCreatePasswordPolicyRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtSecurityPasswordPolicyCreatePasswordPolicy(requestParameters: PasswordPolicyConfigurationApiMgtSecurityPasswordPolicyCreatePasswordPolicyRequest, options?: RawAxiosRequestConfig) {
        return PasswordPolicyConfigurationApiFp(this.configuration).mgtSecurityPasswordPolicyCreatePasswordPolicy(requestParameters.passwordPolicyUpsertParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Update password policy
     * @param {PasswordPolicyConfigurationApiMgtSecurityPasswordPolicyUpdatePasswordPolicyRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtSecurityPasswordPolicyUpdatePasswordPolicy(requestParameters: PasswordPolicyConfigurationApiMgtSecurityPasswordPolicyUpdatePasswordPolicyRequest, options?: RawAxiosRequestConfig) {
        return PasswordPolicyConfigurationApiFp(this.configuration).mgtSecurityPasswordPolicyUpdatePasswordPolicy(requestParameters.id, requestParameters.passwordPolicyUpsertParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Delete password policy
     * @param {PasswordPolicyConfigurationApiMgtSecurityPasswordPolicyDeletePasswordPolicyRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtSecurityPasswordPolicyDeletePasswordPolicy(requestParameters: PasswordPolicyConfigurationApiMgtSecurityPasswordPolicyDeletePasswordPolicyRequest, options?: RawAxiosRequestConfig) {
        return PasswordPolicyConfigurationApiFp(this.configuration).mgtSecurityPasswordPolicyDeletePasswordPolicy(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Enable password policy
     * @param {PasswordPolicyConfigurationApiMgtSecurityPasswordPolicyEnablePasswordPolicyRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtSecurityPasswordPolicyEnablePasswordPolicy(requestParameters: PasswordPolicyConfigurationApiMgtSecurityPasswordPolicyEnablePasswordPolicyRequest, options?: RawAxiosRequestConfig) {
        return PasswordPolicyConfigurationApiFp(this.configuration).mgtSecurityPasswordPolicyEnablePasswordPolicy(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Disable password policy
     * @param {PasswordPolicyConfigurationApiMgtSecurityPasswordPolicyDisablePasswordPolicyRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtSecurityPasswordPolicyDisablePasswordPolicy(requestParameters: PasswordPolicyConfigurationApiMgtSecurityPasswordPolicyDisablePasswordPolicyRequest, options?: RawAxiosRequestConfig) {
        return PasswordPolicyConfigurationApiFp(this.configuration).mgtSecurityPasswordPolicyDisablePasswordPolicy(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Sort password policies
     * @param {PasswordPolicyConfigurationApiMgtSecurityPasswordPolicySortPasswordPoliciesRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtSecurityPasswordPolicySortPasswordPolicies(requestParameters: PasswordPolicyConfigurationApiMgtSecurityPasswordPolicySortPasswordPoliciesRequest, options?: RawAxiosRequestConfig) {
        return PasswordPolicyConfigurationApiFp(this.configuration).mgtSecurityPasswordPolicySortPasswordPolicies(requestParameters.passwordPolicySortParam, options).then((request) => request(this.axios, this.basePath));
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
