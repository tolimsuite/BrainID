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
import type { ApiRestResultListSmsTemplateListResult } from '../models';
/**
 * SmsTemplateApi - axios parameter creator
 */
export const SmsTemplateApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary Get SMS template list
         * @param {MgtSmsTemplateGetSmsTemplateListLanguageEnum} language Language
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSmsTemplateGetSmsTemplateList: async (language: MgtSmsTemplateGetSmsTemplateListLanguageEnum, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'language' is not null or undefined
            assertParamExists('mgtSmsTemplateGetSmsTemplateList', 'language', language)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/sms_template/list`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            if (language !== undefined) {
                localVarQueryParameter['language'] = language;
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
 * SmsTemplateApi - functional programming interface
 */
export const SmsTemplateApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = SmsTemplateApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary Get SMS template list
         * @param {MgtSmsTemplateGetSmsTemplateListLanguageEnum} language Language
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtSmsTemplateGetSmsTemplateList(language: MgtSmsTemplateGetSmsTemplateListLanguageEnum, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultListSmsTemplateListResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtSmsTemplateGetSmsTemplateList(language, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SmsTemplateApi.mgtSmsTemplateGetSmsTemplateList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * SmsTemplateApi - factory interface
 */
export const SmsTemplateApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = SmsTemplateApiFp(configuration)
    return {
        /**
         *
         * @summary Get SMS template list
         * @param {SmsTemplateApiMgtSmsTemplateGetSmsTemplateListRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSmsTemplateGetSmsTemplateList(requestParameters: SmsTemplateApiMgtSmsTemplateGetSmsTemplateListRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultListSmsTemplateListResult> {
            return localVarFp.mgtSmsTemplateGetSmsTemplateList(requestParameters.language, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for mgtSmsTemplateGetSmsTemplateList operation in SmsTemplateApi.
 */
export interface SmsTemplateApiMgtSmsTemplateGetSmsTemplateListRequest {
    /**
     * Language
     */
    readonly language: MgtSmsTemplateGetSmsTemplateListLanguageEnum
}

/**
 * SmsTemplateApi - object-oriented interface
 */
export class SmsTemplateApi extends BaseAPI {
    /**
     *
     * @summary Get SMS template list
     * @param {SmsTemplateApiMgtSmsTemplateGetSmsTemplateListRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtSmsTemplateGetSmsTemplateList(requestParameters: SmsTemplateApiMgtSmsTemplateGetSmsTemplateListRequest, options?: RawAxiosRequestConfig) {
        return SmsTemplateApiFp(this.configuration).mgtSmsTemplateGetSmsTemplateList(requestParameters.language, options).then((request) => request(this.axios, this.basePath));
    }
}

export const MgtSmsTemplateGetSmsTemplateListLanguageEnum = {
    En: 'en',
    Zh: 'zh',
} as const;
export type MgtSmsTemplateGetSmsTemplateListLanguageEnum = typeof MgtSmsTemplateGetSmsTemplateListLanguageEnum[keyof typeof MgtSmsTemplateGetSmsTemplateListLanguageEnum];
