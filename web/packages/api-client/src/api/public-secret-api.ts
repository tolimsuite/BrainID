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
import type { ApiRestResultPublicSecretResult } from '../models';
/**
 * PublicSecretApi - axios parameter creator
 */
export const PublicSecretApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @param {CorePublicSecretGetPublicSecretTypeEnum} type
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        corePublicSecretGetPublicSecret: async (type: CorePublicSecretGetPublicSecretTypeEnum, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'type' is not null or undefined
            assertParamExists('corePublicSecretGetPublicSecret', 'type', type)
            const localVarPath = `/apis/brainid.tolim.cn/v1/public_secret`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            if (type !== undefined) {
                localVarQueryParameter['type'] = type;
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
    }
};

/**
 * PublicSecretApi - functional programming interface
 */
export const PublicSecretApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = PublicSecretApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @param {CorePublicSecretGetPublicSecretTypeEnum} type
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async corePublicSecretGetPublicSecret(type: CorePublicSecretGetPublicSecretTypeEnum, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultPublicSecretResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.corePublicSecretGetPublicSecret(type, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['PublicSecretApi.corePublicSecretGetPublicSecret']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * PublicSecretApi - factory interface
 */
export const PublicSecretApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = PublicSecretApiFp(configuration)
    return {
        /**
         *
         * @param {PublicSecretApiCorePublicSecretGetPublicSecretRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        corePublicSecretGetPublicSecret(requestParameters: PublicSecretApiCorePublicSecretGetPublicSecretRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultPublicSecretResult> {
            return localVarFp.corePublicSecretGetPublicSecret(requestParameters.type, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for corePublicSecretGetPublicSecret operation in PublicSecretApi.
 */
export interface PublicSecretApiCorePublicSecretGetPublicSecretRequest {
    readonly type: CorePublicSecretGetPublicSecretTypeEnum
}

/**
 * PublicSecretApi - object-oriented interface
 */
export class PublicSecretApi extends BaseAPI {
    /**
     *
     * @param {PublicSecretApiCorePublicSecretGetPublicSecretRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public corePublicSecretGetPublicSecret(requestParameters: PublicSecretApiCorePublicSecretGetPublicSecretRequest, options?: RawAxiosRequestConfig) {
        return PublicSecretApiFp(this.configuration).corePublicSecretGetPublicSecret(requestParameters.type, options).then((request) => request(this.axios, this.basePath));
    }
}

export const CorePublicSecretGetPublicSecretTypeEnum = {
    Login: 'login',
    Encrypt: 'encrypt',
} as const;
export type CorePublicSecretGetPublicSecretTypeEnum = typeof CorePublicSecretGetPublicSecretTypeEnum[keyof typeof CorePublicSecretGetPublicSecretTypeEnum];
