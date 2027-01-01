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
import type { ApiRestResultListAppCertListResult } from '../models';
/**
 * AppCertificateApi - axios parameter creator
 */
export const AppCertificateApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary Get app certificate list
         * @param {string} appId App ID
         * @param {MgtAppCertGetAppCertListResultUsingTypeEnum} [usingType] Usage type
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppCertGetAppCertListResult: async (appId: string, usingType?: MgtAppCertGetAppCertListResultUsingTypeEnum, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'appId' is not null or undefined
            assertParamExists('mgtAppCertGetAppCertListResult', 'appId', appId)
            const localVarPath = `/apis/brainid.tolim.cn/v1/app/cert/list`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            if (appId !== undefined) {
                localVarQueryParameter['appId'] = appId;
            }

            if (usingType !== undefined) {
                localVarQueryParameter['usingType'] = usingType;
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
 * AppCertificateApi - functional programming interface
 */
export const AppCertificateApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = AppCertificateApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary Get app certificate list
         * @param {string} appId App ID
         * @param {MgtAppCertGetAppCertListResultUsingTypeEnum} [usingType] Usage type
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAppCertGetAppCertListResult(appId: string, usingType?: MgtAppCertGetAppCertListResultUsingTypeEnum, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultListAppCertListResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAppCertGetAppCertListResult(appId, usingType, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AppCertificateApi.mgtAppCertGetAppCertListResult']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * AppCertificateApi - factory interface
 */
export const AppCertificateApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = AppCertificateApiFp(configuration)
    return {
        /**
         *
         * @summary Get app certificate list
         * @param {AppCertificateApiMgtAppCertGetAppCertListResultRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAppCertGetAppCertListResult(requestParameters: AppCertificateApiMgtAppCertGetAppCertListResultRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultListAppCertListResult> {
            return localVarFp.mgtAppCertGetAppCertListResult(requestParameters.appId, requestParameters.usingType, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for mgtAppCertGetAppCertListResult operation in AppCertificateApi.
 */
export interface AppCertificateApiMgtAppCertGetAppCertListResultRequest {
    /**
     * App ID
     */
    readonly appId: string

    /**
     * Usage type
     */
    readonly usingType?: MgtAppCertGetAppCertListResultUsingTypeEnum
}

/**
 * AppCertificateApi - object-oriented interface
 */
export class AppCertificateApi extends BaseAPI {
    /**
     *
     * @summary Get app certificate list
     * @param {AppCertificateApiMgtAppCertGetAppCertListResultRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAppCertGetAppCertListResult(requestParameters: AppCertificateApiMgtAppCertGetAppCertListResultRequest, options?: RawAxiosRequestConfig) {
        return AppCertificateApiFp(this.configuration).mgtAppCertGetAppCertListResult(requestParameters.appId, requestParameters.usingType, options).then((request) => request(this.axios, this.basePath));
    }
}

export const MgtAppCertGetAppCertListResultUsingTypeEnum = {
    OidcJwk: 'oidc_jwk',
    JwtEncrypt: 'jwt_encrypt',
    SamlSigning: 'saml_signing',
} as const;
export type MgtAppCertGetAppCertListResultUsingTypeEnum = typeof MgtAppCertGetAppCertListResultUsingTypeEnum[keyof typeof MgtAppCertGetAppCertListResultUsingTypeEnum];
