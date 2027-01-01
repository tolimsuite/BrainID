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
import type { ApiRestResultSecurityDefensePolicyConfigResult } from '../models';
// @ts-ignore
import type { SecurityDefensePolicyParam } from '../models';
/**
 * SecurityDefensePolicyApi - axios parameter creator
 */
export const SecurityDefensePolicyApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary Get security policy
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSecurityDefensePolicyGetSecurityPolicyConfig: async (options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/security/defense_policy/config`;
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
         * @summary Save security defense policy
         * @param {SecurityDefensePolicyParam} securityDefensePolicyParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSecurityDefensePolicySaveSecurityDefenseStrategyConfig: async (securityDefensePolicyParam: SecurityDefensePolicyParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'securityDefensePolicyParam' is not null or undefined
            assertParamExists('mgtSecurityDefensePolicySaveSecurityDefenseStrategyConfig', 'securityDefensePolicyParam', securityDefensePolicyParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/security/defense_policy/save`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(securityDefensePolicyParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
    }
};

/**
 * SecurityDefensePolicyApi - functional programming interface
 */
export const SecurityDefensePolicyApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = SecurityDefensePolicyApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary Get security policy
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtSecurityDefensePolicyGetSecurityPolicyConfig(options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultSecurityDefensePolicyConfigResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtSecurityDefensePolicyGetSecurityPolicyConfig(options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SecurityDefensePolicyApi.mgtSecurityDefensePolicyGetSecurityPolicyConfig']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Save security defense policy
         * @param {SecurityDefensePolicyParam} securityDefensePolicyParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtSecurityDefensePolicySaveSecurityDefenseStrategyConfig(securityDefensePolicyParam: SecurityDefensePolicyParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtSecurityDefensePolicySaveSecurityDefenseStrategyConfig(securityDefensePolicyParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SecurityDefensePolicyApi.mgtSecurityDefensePolicySaveSecurityDefenseStrategyConfig']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * SecurityDefensePolicyApi - factory interface
 */
export const SecurityDefensePolicyApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = SecurityDefensePolicyApiFp(configuration)
    return {
        /**
         *
         * @summary Get security policy
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSecurityDefensePolicyGetSecurityPolicyConfig(options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultSecurityDefensePolicyConfigResult> {
            return localVarFp.mgtSecurityDefensePolicyGetSecurityPolicyConfig(options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Save security defense policy
         * @param {SecurityDefensePolicyApiMgtSecurityDefensePolicySaveSecurityDefenseStrategyConfigRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSecurityDefensePolicySaveSecurityDefenseStrategyConfig(requestParameters: SecurityDefensePolicyApiMgtSecurityDefensePolicySaveSecurityDefenseStrategyConfigRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtSecurityDefensePolicySaveSecurityDefenseStrategyConfig(requestParameters.securityDefensePolicyParam, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for mgtSecurityDefensePolicySaveSecurityDefenseStrategyConfig operation in SecurityDefensePolicyApi.
 */
export interface SecurityDefensePolicyApiMgtSecurityDefensePolicySaveSecurityDefenseStrategyConfigRequest {
    readonly securityDefensePolicyParam: SecurityDefensePolicyParam
}

/**
 * SecurityDefensePolicyApi - object-oriented interface
 */
export class SecurityDefensePolicyApi extends BaseAPI {
    /**
     *
     * @summary Get security policy
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtSecurityDefensePolicyGetSecurityPolicyConfig(options?: RawAxiosRequestConfig) {
        return SecurityDefensePolicyApiFp(this.configuration).mgtSecurityDefensePolicyGetSecurityPolicyConfig(options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Save security defense policy
     * @param {SecurityDefensePolicyApiMgtSecurityDefensePolicySaveSecurityDefenseStrategyConfigRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtSecurityDefensePolicySaveSecurityDefenseStrategyConfig(requestParameters: SecurityDefensePolicyApiMgtSecurityDefensePolicySaveSecurityDefenseStrategyConfigRequest, options?: RawAxiosRequestConfig) {
        return SecurityDefensePolicyApiFp(this.configuration).mgtSecurityDefensePolicySaveSecurityDefenseStrategyConfig(requestParameters.securityDefensePolicyParam, options).then((request) => request(this.axios, this.basePath));
    }
}
