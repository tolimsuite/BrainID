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
import type { ApiRestResultMfaConfigurationResult } from '../models';
// @ts-ignore
import type { MfaConfigurationSaveParam } from '../models';
/**
 * MFAConfigurationApi - axios parameter creator
 */
export const MFAConfigurationApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary Get MFA configuration
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtMfaConfigurationGetMfaConfiguration: async (options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/authn/mfa/config`;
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
         * @summary Save MFA configuration
         * @param {MfaConfigurationSaveParam} mfaConfigurationSaveParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtMfaConfigurationSaveMfaConfiguration: async (mfaConfigurationSaveParam: MfaConfigurationSaveParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'mfaConfigurationSaveParam' is not null or undefined
            assertParamExists('mgtMfaConfigurationSaveMfaConfiguration', 'mfaConfigurationSaveParam', mfaConfigurationSaveParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/authn/mfa/config`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(mfaConfigurationSaveParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
    }
};

/**
 * MFAConfigurationApi - functional programming interface
 */
export const MFAConfigurationApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = MFAConfigurationApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary Get MFA configuration
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtMfaConfigurationGetMfaConfiguration(options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultMfaConfigurationResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtMfaConfigurationGetMfaConfiguration(options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['MFAConfigurationApi.mgtMfaConfigurationGetMfaConfiguration']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Save MFA configuration
         * @param {MfaConfigurationSaveParam} mfaConfigurationSaveParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtMfaConfigurationSaveMfaConfiguration(mfaConfigurationSaveParam: MfaConfigurationSaveParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtMfaConfigurationSaveMfaConfiguration(mfaConfigurationSaveParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['MFAConfigurationApi.mgtMfaConfigurationSaveMfaConfiguration']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * MFAConfigurationApi - factory interface
 */
export const MFAConfigurationApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = MFAConfigurationApiFp(configuration)
    return {
        /**
         *
         * @summary Get MFA configuration
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtMfaConfigurationGetMfaConfiguration(options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultMfaConfigurationResult> {
            return localVarFp.mgtMfaConfigurationGetMfaConfiguration(options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Save MFA configuration
         * @param {MFAConfigurationApiMgtMfaConfigurationSaveMfaConfigurationRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtMfaConfigurationSaveMfaConfiguration(requestParameters: MFAConfigurationApiMgtMfaConfigurationSaveMfaConfigurationRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtMfaConfigurationSaveMfaConfiguration(requestParameters.mfaConfigurationSaveParam, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for mgtMfaConfigurationSaveMfaConfiguration operation in MFAConfigurationApi.
 */
export interface MFAConfigurationApiMgtMfaConfigurationSaveMfaConfigurationRequest {
    readonly mfaConfigurationSaveParam: MfaConfigurationSaveParam
}

/**
 * MFAConfigurationApi - object-oriented interface
 */
export class MFAConfigurationApi extends BaseAPI {
    /**
     *
     * @summary Get MFA configuration
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtMfaConfigurationGetMfaConfiguration(options?: RawAxiosRequestConfig) {
        return MFAConfigurationApiFp(this.configuration).mgtMfaConfigurationGetMfaConfiguration(options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Save MFA configuration
     * @param {MFAConfigurationApiMgtMfaConfigurationSaveMfaConfigurationRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtMfaConfigurationSaveMfaConfiguration(requestParameters: MFAConfigurationApiMgtMfaConfigurationSaveMfaConfigurationRequest, options?: RawAxiosRequestConfig) {
        return MFAConfigurationApiFp(this.configuration).mgtMfaConfigurationSaveMfaConfiguration(requestParameters.mfaConfigurationSaveParam, options).then((request) => request(this.axios, this.basePath));
    }
}
