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
import type { ForgetPasswordRequest } from '../models';
// @ts-ignore
import type { PrepareForgetPasswordRequest } from '../models';
/**
 * PasswordResetApi - axios parameter creator
 */
export const PasswordResetApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary Forgot password
         * @param {ForgetPasswordRequest} forgetPasswordRequest
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        authPasswordResetForgetPassword: async (forgetPasswordRequest: ForgetPasswordRequest, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'forgetPasswordRequest' is not null or undefined
            assertParamExists('authPasswordResetForgetPassword', 'forgetPasswordRequest', forgetPasswordRequest)
            const localVarPath = `/apis/brainid.tolim.cn/v1/account/forget_password`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(forgetPasswordRequest, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Send forgot-password verification code
         * @param {string} recipient Verification code recipient (email or phone)
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        authPasswordResetForgetPasswordCode: async (recipient: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'recipient' is not null or undefined
            assertParamExists('authPasswordResetForgetPasswordCode', 'recipient', recipient)
            const localVarPath = `/apis/brainid.tolim.cn/v1/account/forget_password_code`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            if (recipient !== undefined) {
                localVarQueryParameter['recipient'] = recipient;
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
         * @summary Prepare forgot password
         * @param {PrepareForgetPasswordRequest} prepareForgetPasswordRequest
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        authPasswordResetPrepareForgetPassword: async (prepareForgetPasswordRequest: PrepareForgetPasswordRequest, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'prepareForgetPasswordRequest' is not null or undefined
            assertParamExists('authPasswordResetPrepareForgetPassword', 'prepareForgetPasswordRequest', prepareForgetPasswordRequest)
            const localVarPath = `/apis/brainid.tolim.cn/v1/account/prepare_forget_password`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(prepareForgetPasswordRequest, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
    }
};

/**
 * PasswordResetApi - functional programming interface
 */
export const PasswordResetApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = PasswordResetApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary Forgot password
         * @param {ForgetPasswordRequest} forgetPasswordRequest
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async authPasswordResetForgetPassword(forgetPasswordRequest: ForgetPasswordRequest, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.authPasswordResetForgetPassword(forgetPasswordRequest, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['PasswordResetApi.authPasswordResetForgetPassword']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Send forgot-password verification code
         * @param {string} recipient Verification code recipient (email or phone)
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async authPasswordResetForgetPasswordCode(recipient: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.authPasswordResetForgetPasswordCode(recipient, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['PasswordResetApi.authPasswordResetForgetPasswordCode']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Prepare forgot password
         * @param {PrepareForgetPasswordRequest} prepareForgetPasswordRequest
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async authPasswordResetPrepareForgetPassword(prepareForgetPasswordRequest: PrepareForgetPasswordRequest, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.authPasswordResetPrepareForgetPassword(prepareForgetPasswordRequest, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['PasswordResetApi.authPasswordResetPrepareForgetPassword']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * PasswordResetApi - factory interface
 */
export const PasswordResetApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = PasswordResetApiFp(configuration)
    return {
        /**
         *
         * @summary Forgot password
         * @param {PasswordResetApiAuthPasswordResetForgetPasswordRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        authPasswordResetForgetPassword(requestParameters: PasswordResetApiAuthPasswordResetForgetPasswordRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.authPasswordResetForgetPassword(requestParameters.forgetPasswordRequest, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Send forgot-password verification code
         * @param {PasswordResetApiAuthPasswordResetForgetPasswordCodeRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        authPasswordResetForgetPasswordCode(requestParameters: PasswordResetApiAuthPasswordResetForgetPasswordCodeRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.authPasswordResetForgetPasswordCode(requestParameters.recipient, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Prepare forgot password
         * @param {PasswordResetApiAuthPasswordResetPrepareForgetPasswordRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        authPasswordResetPrepareForgetPassword(requestParameters: PasswordResetApiAuthPasswordResetPrepareForgetPasswordRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.authPasswordResetPrepareForgetPassword(requestParameters.prepareForgetPasswordRequest, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for authPasswordResetForgetPassword operation in PasswordResetApi.
 */
export interface PasswordResetApiAuthPasswordResetForgetPasswordRequest {
    readonly forgetPasswordRequest: ForgetPasswordRequest
}

/**
 * Request parameters for authPasswordResetForgetPasswordCode operation in PasswordResetApi.
 */
export interface PasswordResetApiAuthPasswordResetForgetPasswordCodeRequest {
    /**
     * Verification code recipient (email or phone)
     */
    readonly recipient: string
}

/**
 * Request parameters for authPasswordResetPrepareForgetPassword operation in PasswordResetApi.
 */
export interface PasswordResetApiAuthPasswordResetPrepareForgetPasswordRequest {
    readonly prepareForgetPasswordRequest: PrepareForgetPasswordRequest
}

/**
 * PasswordResetApi - object-oriented interface
 */
export class PasswordResetApi extends BaseAPI {
    /**
     *
     * @summary Forgot password
     * @param {PasswordResetApiAuthPasswordResetForgetPasswordRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public authPasswordResetForgetPassword(requestParameters: PasswordResetApiAuthPasswordResetForgetPasswordRequest, options?: RawAxiosRequestConfig) {
        return PasswordResetApiFp(this.configuration).authPasswordResetForgetPassword(requestParameters.forgetPasswordRequest, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Send forgot-password verification code
     * @param {PasswordResetApiAuthPasswordResetForgetPasswordCodeRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public authPasswordResetForgetPasswordCode(requestParameters: PasswordResetApiAuthPasswordResetForgetPasswordCodeRequest, options?: RawAxiosRequestConfig) {
        return PasswordResetApiFp(this.configuration).authPasswordResetForgetPasswordCode(requestParameters.recipient, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Prepare forgot password
     * @param {PasswordResetApiAuthPasswordResetPrepareForgetPasswordRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public authPasswordResetPrepareForgetPassword(requestParameters: PasswordResetApiAuthPasswordResetPrepareForgetPasswordRequest, options?: RawAxiosRequestConfig) {
        return PasswordResetApiFp(this.configuration).authPasswordResetPrepareForgetPassword(requestParameters.prepareForgetPasswordRequest, options).then((request) => request(this.axios, this.basePath));
    }
}
