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
import type { ApiRestResultEmailProviderConfigResult } from '../models';
// @ts-ignore
import type { MailProviderSaveParam } from '../models';
/**
 * MailProviderApi - axios parameter creator
 */
export const MailProviderApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary Disable mail provider
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtMailProviderDisableMailProvider: async (options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/message/mail_provider/disable`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'PUT', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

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
         * @summary Get mail provider configuration
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtMailProviderGetEmailProviderConfig: async (options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/message/mail_provider/config`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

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
         * @summary Save mail provider configuration
         * @param {MailProviderSaveParam} mailProviderSaveParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtMailProviderSaveEmailProviderConfig: async (mailProviderSaveParam: MailProviderSaveParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'mailProviderSaveParam' is not null or undefined
            assertParamExists('mgtMailProviderSaveEmailProviderConfig', 'mailProviderSaveParam', mailProviderSaveParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/message/mail_provider/save`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(mailProviderSaveParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Send test email
         * @param {MgtMailProviderSendMailMailTypeEnum} mailType
         * @param {string} receiver
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtMailProviderSendMail: async (mailType: MgtMailProviderSendMailMailTypeEnum, receiver: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'mailType' is not null or undefined
            assertParamExists('mgtMailProviderSendMail', 'mailType', mailType)
            // verify required parameter 'receiver' is not null or undefined
            assertParamExists('mgtMailProviderSendMail', 'receiver', receiver)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/message/mail_provider/test`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            if (mailType !== undefined) {
                localVarQueryParameter['mailType'] = mailType;
            }

            if (receiver !== undefined) {
                localVarQueryParameter['receiver'] = receiver;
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
 * MailProviderApi - functional programming interface
 */
export const MailProviderApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = MailProviderApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary Disable mail provider
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtMailProviderDisableMailProvider(options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtMailProviderDisableMailProvider(options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['MailProviderApi.mgtMailProviderDisableMailProvider']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get mail provider configuration
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtMailProviderGetEmailProviderConfig(options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultEmailProviderConfigResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtMailProviderGetEmailProviderConfig(options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['MailProviderApi.mgtMailProviderGetEmailProviderConfig']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Save mail provider configuration
         * @param {MailProviderSaveParam} mailProviderSaveParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtMailProviderSaveEmailProviderConfig(mailProviderSaveParam: MailProviderSaveParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtMailProviderSaveEmailProviderConfig(mailProviderSaveParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['MailProviderApi.mgtMailProviderSaveEmailProviderConfig']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Send test email
         * @param {MgtMailProviderSendMailMailTypeEnum} mailType
         * @param {string} receiver
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtMailProviderSendMail(mailType: MgtMailProviderSendMailMailTypeEnum, receiver: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtMailProviderSendMail(mailType, receiver, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['MailProviderApi.mgtMailProviderSendMail']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * MailProviderApi - factory interface
 */
export const MailProviderApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = MailProviderApiFp(configuration)
    return {
        /**
         *
         * @summary Disable mail provider
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtMailProviderDisableMailProvider(options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtMailProviderDisableMailProvider(options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get mail provider configuration
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtMailProviderGetEmailProviderConfig(options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultEmailProviderConfigResult> {
            return localVarFp.mgtMailProviderGetEmailProviderConfig(options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Save mail provider configuration
         * @param {MailProviderApiMgtMailProviderSaveEmailProviderConfigRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtMailProviderSaveEmailProviderConfig(requestParameters: MailProviderApiMgtMailProviderSaveEmailProviderConfigRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtMailProviderSaveEmailProviderConfig(requestParameters.mailProviderSaveParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Send test email
         * @param {MailProviderApiMgtMailProviderSendMailRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtMailProviderSendMail(requestParameters: MailProviderApiMgtMailProviderSendMailRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtMailProviderSendMail(requestParameters.mailType, requestParameters.receiver, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for mgtMailProviderSaveEmailProviderConfig operation in MailProviderApi.
 */
export interface MailProviderApiMgtMailProviderSaveEmailProviderConfigRequest {
    readonly mailProviderSaveParam: MailProviderSaveParam
}

/**
 * Request parameters for mgtMailProviderSendMail operation in MailProviderApi.
 */
export interface MailProviderApiMgtMailProviderSendMailRequest {
    readonly mailType: MgtMailProviderSendMailMailTypeEnum

    readonly receiver: string
}

/**
 * MailProviderApi - object-oriented interface
 */
export class MailProviderApi extends BaseAPI {
    /**
     *
     * @summary Disable mail provider
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtMailProviderDisableMailProvider(options?: RawAxiosRequestConfig) {
        return MailProviderApiFp(this.configuration).mgtMailProviderDisableMailProvider(options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get mail provider configuration
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtMailProviderGetEmailProviderConfig(options?: RawAxiosRequestConfig) {
        return MailProviderApiFp(this.configuration).mgtMailProviderGetEmailProviderConfig(options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Save mail provider configuration
     * @param {MailProviderApiMgtMailProviderSaveEmailProviderConfigRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtMailProviderSaveEmailProviderConfig(requestParameters: MailProviderApiMgtMailProviderSaveEmailProviderConfigRequest, options?: RawAxiosRequestConfig) {
        return MailProviderApiFp(this.configuration).mgtMailProviderSaveEmailProviderConfig(requestParameters.mailProviderSaveParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Send test email
     * @param {MailProviderApiMgtMailProviderSendMailRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtMailProviderSendMail(requestParameters: MailProviderApiMgtMailProviderSendMailRequest, options?: RawAxiosRequestConfig) {
        return MailProviderApiFp(this.configuration).mgtMailProviderSendMail(requestParameters.mailType, requestParameters.receiver, options).then((request) => request(this.axios, this.basePath));
    }
}

export const MgtMailProviderSendMailMailTypeEnum = {
    BindEmail: 'bind_email',
    UpdateBindMail: 'update_bind_mail',
    ForgetPassword: 'forget_password',
    UpdatePassword: 'update_password',
    ResetPassword: 'reset_password',
    ResetPasswordConfirm: 'reset_password_confirm',
    Login: 'login',
    Mfa: 'mfa',
    PasswordSoonExpiredRemind: 'password_soon_expired_remind',
    WelcomeMail: 'welcome_mail',
} as const;
export type MgtMailProviderSendMailMailTypeEnum = typeof MgtMailProviderSendMailMailTypeEnum[keyof typeof MgtMailProviderSendMailMailTypeEnum];
