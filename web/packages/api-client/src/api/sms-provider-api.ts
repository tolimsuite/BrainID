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
import type { ApiRestResultSmsProviderConfigResult } from '../models';
// @ts-ignore
import type { SmsProviderSaveParam } from '../models';
/**
 * SmsProviderApi - axios parameter creator
 */
export const SmsProviderApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary Disable SMS provider
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSmsProviderDisableSmsProvider: async (options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/message/sms_provider/disable`;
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
         * @summary Get SMS provider configuration
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSmsProviderGetSmsProviderConfig: async (options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/message/sms_provider/config`;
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
         * @summary Save SMS provider configuration
         * @param {SmsProviderSaveParam} smsProviderSaveParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSmsProviderSaveSmsProviderConfig: async (smsProviderSaveParam: SmsProviderSaveParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'smsProviderSaveParam' is not null or undefined
            assertParamExists('mgtSmsProviderSaveSmsProviderConfig', 'smsProviderSaveParam', smsProviderSaveParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/message/sms_provider/save`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(smsProviderSaveParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Send test SMS
         * @param {MgtSmsProviderSendSmsSmsTypeEnum} smsType
         * @param {string} receiver
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSmsProviderSendSms: async (smsType: MgtSmsProviderSendSmsSmsTypeEnum, receiver: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'smsType' is not null or undefined
            assertParamExists('mgtSmsProviderSendSms', 'smsType', smsType)
            // verify required parameter 'receiver' is not null or undefined
            assertParamExists('mgtSmsProviderSendSms', 'receiver', receiver)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/message/sms_provider/test`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            if (smsType !== undefined) {
                localVarQueryParameter['smsType'] = smsType;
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
 * SmsProviderApi - functional programming interface
 */
export const SmsProviderApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = SmsProviderApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary Disable SMS provider
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtSmsProviderDisableSmsProvider(options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtSmsProviderDisableSmsProvider(options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SmsProviderApi.mgtSmsProviderDisableSmsProvider']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get SMS provider configuration
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtSmsProviderGetSmsProviderConfig(options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultSmsProviderConfigResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtSmsProviderGetSmsProviderConfig(options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SmsProviderApi.mgtSmsProviderGetSmsProviderConfig']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Save SMS provider configuration
         * @param {SmsProviderSaveParam} smsProviderSaveParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtSmsProviderSaveSmsProviderConfig(smsProviderSaveParam: SmsProviderSaveParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtSmsProviderSaveSmsProviderConfig(smsProviderSaveParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SmsProviderApi.mgtSmsProviderSaveSmsProviderConfig']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Send test SMS
         * @param {MgtSmsProviderSendSmsSmsTypeEnum} smsType
         * @param {string} receiver
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtSmsProviderSendSms(smsType: MgtSmsProviderSendSmsSmsTypeEnum, receiver: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtSmsProviderSendSms(smsType, receiver, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SmsProviderApi.mgtSmsProviderSendSms']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * SmsProviderApi - factory interface
 */
export const SmsProviderApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = SmsProviderApiFp(configuration)
    return {
        /**
         *
         * @summary Disable SMS provider
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSmsProviderDisableSmsProvider(options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtSmsProviderDisableSmsProvider(options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get SMS provider configuration
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSmsProviderGetSmsProviderConfig(options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultSmsProviderConfigResult> {
            return localVarFp.mgtSmsProviderGetSmsProviderConfig(options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Save SMS provider configuration
         * @param {SmsProviderApiMgtSmsProviderSaveSmsProviderConfigRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSmsProviderSaveSmsProviderConfig(requestParameters: SmsProviderApiMgtSmsProviderSaveSmsProviderConfigRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtSmsProviderSaveSmsProviderConfig(requestParameters.smsProviderSaveParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Send test SMS
         * @param {SmsProviderApiMgtSmsProviderSendSmsRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtSmsProviderSendSms(requestParameters: SmsProviderApiMgtSmsProviderSendSmsRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtSmsProviderSendSms(requestParameters.smsType, requestParameters.receiver, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for mgtSmsProviderSaveSmsProviderConfig operation in SmsProviderApi.
 */
export interface SmsProviderApiMgtSmsProviderSaveSmsProviderConfigRequest {
    readonly smsProviderSaveParam: SmsProviderSaveParam
}

/**
 * Request parameters for mgtSmsProviderSendSms operation in SmsProviderApi.
 */
export interface SmsProviderApiMgtSmsProviderSendSmsRequest {
    readonly smsType: MgtSmsProviderSendSmsSmsTypeEnum

    readonly receiver: string
}

/**
 * SmsProviderApi - object-oriented interface
 */
export class SmsProviderApi extends BaseAPI {
    /**
     *
     * @summary Disable SMS provider
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtSmsProviderDisableSmsProvider(options?: RawAxiosRequestConfig) {
        return SmsProviderApiFp(this.configuration).mgtSmsProviderDisableSmsProvider(options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get SMS provider configuration
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtSmsProviderGetSmsProviderConfig(options?: RawAxiosRequestConfig) {
        return SmsProviderApiFp(this.configuration).mgtSmsProviderGetSmsProviderConfig(options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Save SMS provider configuration
     * @param {SmsProviderApiMgtSmsProviderSaveSmsProviderConfigRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtSmsProviderSaveSmsProviderConfig(requestParameters: SmsProviderApiMgtSmsProviderSaveSmsProviderConfigRequest, options?: RawAxiosRequestConfig) {
        return SmsProviderApiFp(this.configuration).mgtSmsProviderSaveSmsProviderConfig(requestParameters.smsProviderSaveParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Send test SMS
     * @param {SmsProviderApiMgtSmsProviderSendSmsRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtSmsProviderSendSms(requestParameters: SmsProviderApiMgtSmsProviderSendSmsRequest, options?: RawAxiosRequestConfig) {
        return SmsProviderApiFp(this.configuration).mgtSmsProviderSendSms(requestParameters.smsType, requestParameters.receiver, options).then((request) => request(this.axios, this.basePath));
    }
}

export const MgtSmsProviderSendSmsSmsTypeEnum = {
    BindPhone: 'bind_phone',
    BindPhoneSuccess: 'bind_phone_success',
    UpdatePhone: 'update_phone',
    ForgetPassword: 'forget_password',
    UpdatePassword: 'update_password',
    ResetPassword: 'reset_password',
    ResetPasswordSuccess: 'reset_password_success',
    Login: 'login',
    Mfa: 'mfa',
    WelcomeSms: 'welcome_sms',
    PasswordSoonExpiredRemind: 'password_soon_expired_remind',
} as const;
export type MgtSmsProviderSendSmsSmsTypeEnum = typeof MgtSmsProviderSendSmsSmsTypeEnum[keyof typeof MgtSmsProviderSendSmsSmsTypeEnum];
