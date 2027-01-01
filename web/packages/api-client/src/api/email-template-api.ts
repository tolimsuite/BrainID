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
import type { ApiRestResultEmailTemplateResult } from '../models';
// @ts-ignore
import type { ApiRestResultListEmailTemplateListResult } from '../models';
// @ts-ignore
import type { EmailCustomTemplateSaveParam } from '../models';
/**
 * EmailTemplateApi - axios parameter creator
 */
export const EmailTemplateApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary Disable custom email template
         * @param {string} type
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtMailTemplateDisableCustomEmailTemplate: async (type: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'type' is not null or undefined
            assertParamExists('mgtMailTemplateDisableCustomEmailTemplate', 'type', type)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/mail_template/disable_custom/{type}`
                .replace('{type}', encodeURIComponent(String(type)));
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'PUT', ...baseOptions, ...options};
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
         * @summary Get email template details
         * @param {string} type
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtMailTemplateGetEmailTemplate: async (type: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'type' is not null or undefined
            assertParamExists('mgtMailTemplateGetEmailTemplate', 'type', type)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/mail_template/{type}`
                .replace('{type}', encodeURIComponent(String(type)));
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
         * @summary Get email template list
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtMailTemplateGetEmailTemplateList: async (options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/mail_template/list`;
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
         * @summary Save Email template
         * @param {string} type
         * @param {EmailCustomTemplateSaveParam} emailCustomTemplateSaveParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtMailTemplateSaveCustomEmailTemplate: async (type: string, emailCustomTemplateSaveParam: EmailCustomTemplateSaveParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'type' is not null or undefined
            assertParamExists('mgtMailTemplateSaveCustomEmailTemplate', 'type', type)
            // verify required parameter 'emailCustomTemplateSaveParam' is not null or undefined
            assertParamExists('mgtMailTemplateSaveCustomEmailTemplate', 'emailCustomTemplateSaveParam', emailCustomTemplateSaveParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/mail_template/save_custom/{type}`
                .replace('{type}', encodeURIComponent(String(type)));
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
            localVarRequestOptions.data = serializeDataIfNeeded(emailCustomTemplateSaveParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
    }
};

/**
 * EmailTemplateApi - functional programming interface
 */
export const EmailTemplateApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = EmailTemplateApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary Disable custom email template
         * @param {string} type
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtMailTemplateDisableCustomEmailTemplate(type: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtMailTemplateDisableCustomEmailTemplate(type, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['EmailTemplateApi.mgtMailTemplateDisableCustomEmailTemplate']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get email template details
         * @param {string} type
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtMailTemplateGetEmailTemplate(type: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultEmailTemplateResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtMailTemplateGetEmailTemplate(type, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['EmailTemplateApi.mgtMailTemplateGetEmailTemplate']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get email template list
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtMailTemplateGetEmailTemplateList(options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultListEmailTemplateListResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtMailTemplateGetEmailTemplateList(options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['EmailTemplateApi.mgtMailTemplateGetEmailTemplateList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Save Email template
         * @param {string} type
         * @param {EmailCustomTemplateSaveParam} emailCustomTemplateSaveParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtMailTemplateSaveCustomEmailTemplate(type: string, emailCustomTemplateSaveParam: EmailCustomTemplateSaveParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtMailTemplateSaveCustomEmailTemplate(type, emailCustomTemplateSaveParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['EmailTemplateApi.mgtMailTemplateSaveCustomEmailTemplate']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * EmailTemplateApi - factory interface
 */
export const EmailTemplateApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = EmailTemplateApiFp(configuration)
    return {
        /**
         *
         * @summary Disable custom email template
         * @param {EmailTemplateApiMgtMailTemplateDisableCustomEmailTemplateRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtMailTemplateDisableCustomEmailTemplate(requestParameters: EmailTemplateApiMgtMailTemplateDisableCustomEmailTemplateRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtMailTemplateDisableCustomEmailTemplate(requestParameters.type, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get email template details
         * @param {EmailTemplateApiMgtMailTemplateGetEmailTemplateRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtMailTemplateGetEmailTemplate(requestParameters: EmailTemplateApiMgtMailTemplateGetEmailTemplateRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultEmailTemplateResult> {
            return localVarFp.mgtMailTemplateGetEmailTemplate(requestParameters.type, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get email template list
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtMailTemplateGetEmailTemplateList(options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultListEmailTemplateListResult> {
            return localVarFp.mgtMailTemplateGetEmailTemplateList(options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Save Email template
         * @param {EmailTemplateApiMgtMailTemplateSaveCustomEmailTemplateRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtMailTemplateSaveCustomEmailTemplate(requestParameters: EmailTemplateApiMgtMailTemplateSaveCustomEmailTemplateRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtMailTemplateSaveCustomEmailTemplate(requestParameters.type, requestParameters.emailCustomTemplateSaveParam, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for mgtMailTemplateDisableCustomEmailTemplate operation in EmailTemplateApi.
 */
export interface EmailTemplateApiMgtMailTemplateDisableCustomEmailTemplateRequest {
    readonly type: string
}

/**
 * Request parameters for mgtMailTemplateGetEmailTemplate operation in EmailTemplateApi.
 */
export interface EmailTemplateApiMgtMailTemplateGetEmailTemplateRequest {
    readonly type: string
}

/**
 * Request parameters for mgtMailTemplateSaveCustomEmailTemplate operation in EmailTemplateApi.
 */
export interface EmailTemplateApiMgtMailTemplateSaveCustomEmailTemplateRequest {
    readonly type: string

    readonly emailCustomTemplateSaveParam: EmailCustomTemplateSaveParam
}

/**
 * EmailTemplateApi - object-oriented interface
 */
export class EmailTemplateApi extends BaseAPI {
    /**
     *
     * @summary Disable custom email template
     * @param {EmailTemplateApiMgtMailTemplateDisableCustomEmailTemplateRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtMailTemplateDisableCustomEmailTemplate(requestParameters: EmailTemplateApiMgtMailTemplateDisableCustomEmailTemplateRequest, options?: RawAxiosRequestConfig) {
        return EmailTemplateApiFp(this.configuration).mgtMailTemplateDisableCustomEmailTemplate(requestParameters.type, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get email template details
     * @param {EmailTemplateApiMgtMailTemplateGetEmailTemplateRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtMailTemplateGetEmailTemplate(requestParameters: EmailTemplateApiMgtMailTemplateGetEmailTemplateRequest, options?: RawAxiosRequestConfig) {
        return EmailTemplateApiFp(this.configuration).mgtMailTemplateGetEmailTemplate(requestParameters.type, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get email template list
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtMailTemplateGetEmailTemplateList(options?: RawAxiosRequestConfig) {
        return EmailTemplateApiFp(this.configuration).mgtMailTemplateGetEmailTemplateList(options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Save Email template
     * @param {EmailTemplateApiMgtMailTemplateSaveCustomEmailTemplateRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtMailTemplateSaveCustomEmailTemplate(requestParameters: EmailTemplateApiMgtMailTemplateSaveCustomEmailTemplateRequest, options?: RawAxiosRequestConfig) {
        return EmailTemplateApiFp(this.configuration).mgtMailTemplateSaveCustomEmailTemplate(requestParameters.type, requestParameters.emailCustomTemplateSaveParam, options).then((request) => request(this.axios, this.basePath));
    }
}
