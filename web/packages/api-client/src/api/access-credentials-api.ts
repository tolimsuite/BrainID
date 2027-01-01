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
import type { GetAccessTokenRequest } from '../models';
// @ts-ignore
import type { GetAccessTokenResponse } from '../models';
/**
 * AccessCredentialsApi - axios parameter creator
 */
export const AccessCredentialsApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary Get access token
         * @param {GetAccessTokenRequest} [getAccessTokenRequest]
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiAuthorizationGetAccessToken: async (getAccessTokenRequest?: GetAccessTokenRequest, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/auth/access_token`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(getAccessTokenRequest, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
    }
};

/**
 * AccessCredentialsApi - functional programming interface
 */
export const AccessCredentialsApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = AccessCredentialsApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary Get access token
         * @param {GetAccessTokenRequest} [getAccessTokenRequest]
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async openapiAuthorizationGetAccessToken(getAccessTokenRequest?: GetAccessTokenRequest, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<GetAccessTokenResponse>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.openapiAuthorizationGetAccessToken(getAccessTokenRequest, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AccessCredentialsApi.openapiAuthorizationGetAccessToken']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * AccessCredentialsApi - factory interface
 */
export const AccessCredentialsApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = AccessCredentialsApiFp(configuration)
    return {
        /**
         *
         * @summary Get access token
         * @param {AccessCredentialsApiOpenapiAuthorizationGetAccessTokenRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiAuthorizationGetAccessToken(requestParameters: AccessCredentialsApiOpenapiAuthorizationGetAccessTokenRequest = {}, options?: RawAxiosRequestConfig): AxiosPromise<GetAccessTokenResponse> {
            return localVarFp.openapiAuthorizationGetAccessToken(requestParameters.getAccessTokenRequest, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for openapiAuthorizationGetAccessToken operation in AccessCredentialsApi.
 */
export interface AccessCredentialsApiOpenapiAuthorizationGetAccessTokenRequest {
    readonly getAccessTokenRequest?: GetAccessTokenRequest
}

/**
 * AccessCredentialsApi - object-oriented interface
 */
export class AccessCredentialsApi extends BaseAPI {
    /**
     *
     * @summary Get access token
     * @param {AccessCredentialsApiOpenapiAuthorizationGetAccessTokenRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public openapiAuthorizationGetAccessToken(requestParameters: AccessCredentialsApiOpenapiAuthorizationGetAccessTokenRequest = {}, options?: RawAxiosRequestConfig) {
        return AccessCredentialsApiFp(this.configuration).openapiAuthorizationGetAccessToken(requestParameters.getAccessTokenRequest, options).then((request) => request(this.axios, this.basePath));
    }
}
