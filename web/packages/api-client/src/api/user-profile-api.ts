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
import type { ChangeEmailRequest } from '../models';
// @ts-ignore
import type { ChangePhoneRequest } from '../models';
// @ts-ignore
import type { ForgetPasswordRequest } from '../models';
// @ts-ignore
import type { MgtChangePasswordRequest } from '../models';
// @ts-ignore
import type { MgtUpdateUserInfoRequest } from '../models';
// @ts-ignore
import type { PrepareChangeEmailRequest } from '../models';
// @ts-ignore
import type { PrepareChangePhoneRequest } from '../models';
// @ts-ignore
import type { PrepareForgetPasswordRequest } from '../models';
/**
 * UserProfileApi - axios parameter creator
 */
export const UserProfileApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary Update Email
         * @param {ChangeEmailRequest} changeEmailRequest
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserProfileChangeEmail: async (changeEmailRequest: ChangeEmailRequest, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'changeEmailRequest' is not null or undefined
            assertParamExists('mgtUserProfileChangeEmail', 'changeEmailRequest', changeEmailRequest)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user/profile/change_email`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(changeEmailRequest, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Update account information
         * @param {MgtUpdateUserInfoRequest} mgtUpdateUserInfoRequest
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserProfileChangeInfo: async (mgtUpdateUserInfoRequest: MgtUpdateUserInfoRequest, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'mgtUpdateUserInfoRequest' is not null or undefined
            assertParamExists('mgtUserProfileChangeInfo', 'mgtUpdateUserInfoRequest', mgtUpdateUserInfoRequest)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user/profile/change_info`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(mgtUpdateUserInfoRequest, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Update Account password
         * @param {MgtChangePasswordRequest} mgtChangePasswordRequest
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserProfileChangePassword: async (mgtChangePasswordRequest: MgtChangePasswordRequest, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'mgtChangePasswordRequest' is not null or undefined
            assertParamExists('mgtUserProfileChangePassword', 'mgtChangePasswordRequest', mgtChangePasswordRequest)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user/profile/change_password`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(mgtChangePasswordRequest, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Change phone
         * @param {ChangePhoneRequest} changePhoneRequest
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserProfileChangePhone: async (changePhoneRequest: ChangePhoneRequest, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'changePhoneRequest' is not null or undefined
            assertParamExists('mgtUserProfileChangePhone', 'changePhoneRequest', changePhoneRequest)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user/profile/change_phone`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(changePhoneRequest, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Forgot password
         * @param {ForgetPasswordRequest} forgetPasswordRequest
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserProfileForgetPassword: async (forgetPasswordRequest: ForgetPasswordRequest, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'forgetPasswordRequest' is not null or undefined
            assertParamExists('mgtUserProfileForgetPassword', 'forgetPasswordRequest', forgetPasswordRequest)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user/profile/forget_password`;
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
        mgtUserProfileForgetPasswordCode: async (recipient: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'recipient' is not null or undefined
            assertParamExists('mgtUserProfileForgetPasswordCode', 'recipient', recipient)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user/profile/forget_password_code`;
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
         * @summary Prepare email change
         * @param {PrepareChangeEmailRequest} prepareChangeEmailRequest
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserProfilePrepareChangeEmail: async (prepareChangeEmailRequest: PrepareChangeEmailRequest, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'prepareChangeEmailRequest' is not null or undefined
            assertParamExists('mgtUserProfilePrepareChangeEmail', 'prepareChangeEmailRequest', prepareChangeEmailRequest)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user/profile/prepare_change_email`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(prepareChangeEmailRequest, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Prepare phone change
         * @param {PrepareChangePhoneRequest} prepareChangePhoneRequest
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserProfilePrepareChangePhone: async (prepareChangePhoneRequest: PrepareChangePhoneRequest, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'prepareChangePhoneRequest' is not null or undefined
            assertParamExists('mgtUserProfilePrepareChangePhone', 'prepareChangePhoneRequest', prepareChangePhoneRequest)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user/profile/prepare_change_phone`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(prepareChangePhoneRequest, localVarRequestOptions, configuration)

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
        mgtUserProfilePrepareForgetPassword: async (prepareForgetPasswordRequest: PrepareForgetPasswordRequest, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'prepareForgetPasswordRequest' is not null or undefined
            assertParamExists('mgtUserProfilePrepareForgetPassword', 'prepareForgetPasswordRequest', prepareForgetPasswordRequest)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user/profile/prepare_forget_password`;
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
 * UserProfileApi - functional programming interface
 */
export const UserProfileApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = UserProfileApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary Update Email
         * @param {ChangeEmailRequest} changeEmailRequest
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserProfileChangeEmail(changeEmailRequest: ChangeEmailRequest, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserProfileChangeEmail(changeEmailRequest, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserProfileApi.mgtUserProfileChangeEmail']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Update account information
         * @param {MgtUpdateUserInfoRequest} mgtUpdateUserInfoRequest
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserProfileChangeInfo(mgtUpdateUserInfoRequest: MgtUpdateUserInfoRequest, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserProfileChangeInfo(mgtUpdateUserInfoRequest, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserProfileApi.mgtUserProfileChangeInfo']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Update Account password
         * @param {MgtChangePasswordRequest} mgtChangePasswordRequest
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserProfileChangePassword(mgtChangePasswordRequest: MgtChangePasswordRequest, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserProfileChangePassword(mgtChangePasswordRequest, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserProfileApi.mgtUserProfileChangePassword']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Change phone
         * @param {ChangePhoneRequest} changePhoneRequest
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserProfileChangePhone(changePhoneRequest: ChangePhoneRequest, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserProfileChangePhone(changePhoneRequest, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserProfileApi.mgtUserProfileChangePhone']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Forgot password
         * @param {ForgetPasswordRequest} forgetPasswordRequest
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserProfileForgetPassword(forgetPasswordRequest: ForgetPasswordRequest, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserProfileForgetPassword(forgetPasswordRequest, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserProfileApi.mgtUserProfileForgetPassword']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Send forgot-password verification code
         * @param {string} recipient Verification code recipient (email or phone)
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserProfileForgetPasswordCode(recipient: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserProfileForgetPasswordCode(recipient, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserProfileApi.mgtUserProfileForgetPasswordCode']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Prepare email change
         * @param {PrepareChangeEmailRequest} prepareChangeEmailRequest
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserProfilePrepareChangeEmail(prepareChangeEmailRequest: PrepareChangeEmailRequest, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserProfilePrepareChangeEmail(prepareChangeEmailRequest, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserProfileApi.mgtUserProfilePrepareChangeEmail']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Prepare phone change
         * @param {PrepareChangePhoneRequest} prepareChangePhoneRequest
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserProfilePrepareChangePhone(prepareChangePhoneRequest: PrepareChangePhoneRequest, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserProfilePrepareChangePhone(prepareChangePhoneRequest, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserProfileApi.mgtUserProfilePrepareChangePhone']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Prepare forgot password
         * @param {PrepareForgetPasswordRequest} prepareForgetPasswordRequest
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserProfilePrepareForgetPassword(prepareForgetPasswordRequest: PrepareForgetPasswordRequest, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserProfilePrepareForgetPassword(prepareForgetPasswordRequest, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserProfileApi.mgtUserProfilePrepareForgetPassword']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * UserProfileApi - factory interface
 */
export const UserProfileApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = UserProfileApiFp(configuration)
    return {
        /**
         *
         * @summary Update Email
         * @param {UserProfileApiMgtUserProfileChangeEmailRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserProfileChangeEmail(requestParameters: UserProfileApiMgtUserProfileChangeEmailRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtUserProfileChangeEmail(requestParameters.changeEmailRequest, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Update account information
         * @param {UserProfileApiMgtUserProfileChangeInfoRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserProfileChangeInfo(requestParameters: UserProfileApiMgtUserProfileChangeInfoRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtUserProfileChangeInfo(requestParameters.mgtUpdateUserInfoRequest, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Update Account password
         * @param {UserProfileApiMgtUserProfileChangePasswordRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserProfileChangePassword(requestParameters: UserProfileApiMgtUserProfileChangePasswordRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtUserProfileChangePassword(requestParameters.mgtChangePasswordRequest, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Change phone
         * @param {UserProfileApiMgtUserProfileChangePhoneRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserProfileChangePhone(requestParameters: UserProfileApiMgtUserProfileChangePhoneRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtUserProfileChangePhone(requestParameters.changePhoneRequest, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Forgot password
         * @param {UserProfileApiMgtUserProfileForgetPasswordRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserProfileForgetPassword(requestParameters: UserProfileApiMgtUserProfileForgetPasswordRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtUserProfileForgetPassword(requestParameters.forgetPasswordRequest, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Send forgot-password verification code
         * @param {UserProfileApiMgtUserProfileForgetPasswordCodeRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserProfileForgetPasswordCode(requestParameters: UserProfileApiMgtUserProfileForgetPasswordCodeRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtUserProfileForgetPasswordCode(requestParameters.recipient, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Prepare email change
         * @param {UserProfileApiMgtUserProfilePrepareChangeEmailRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserProfilePrepareChangeEmail(requestParameters: UserProfileApiMgtUserProfilePrepareChangeEmailRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtUserProfilePrepareChangeEmail(requestParameters.prepareChangeEmailRequest, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Prepare phone change
         * @param {UserProfileApiMgtUserProfilePrepareChangePhoneRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserProfilePrepareChangePhone(requestParameters: UserProfileApiMgtUserProfilePrepareChangePhoneRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtUserProfilePrepareChangePhone(requestParameters.prepareChangePhoneRequest, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Prepare forgot password
         * @param {UserProfileApiMgtUserProfilePrepareForgetPasswordRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserProfilePrepareForgetPassword(requestParameters: UserProfileApiMgtUserProfilePrepareForgetPasswordRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtUserProfilePrepareForgetPassword(requestParameters.prepareForgetPasswordRequest, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for mgtUserProfileChangeEmail operation in UserProfileApi.
 */
export interface UserProfileApiMgtUserProfileChangeEmailRequest {
    readonly changeEmailRequest: ChangeEmailRequest
}

/**
 * Request parameters for mgtUserProfileChangeInfo operation in UserProfileApi.
 */
export interface UserProfileApiMgtUserProfileChangeInfoRequest {
    readonly mgtUpdateUserInfoRequest: MgtUpdateUserInfoRequest
}

/**
 * Request parameters for mgtUserProfileChangePassword operation in UserProfileApi.
 */
export interface UserProfileApiMgtUserProfileChangePasswordRequest {
    readonly mgtChangePasswordRequest: MgtChangePasswordRequest
}

/**
 * Request parameters for mgtUserProfileChangePhone operation in UserProfileApi.
 */
export interface UserProfileApiMgtUserProfileChangePhoneRequest {
    readonly changePhoneRequest: ChangePhoneRequest
}

/**
 * Request parameters for mgtUserProfileForgetPassword operation in UserProfileApi.
 */
export interface UserProfileApiMgtUserProfileForgetPasswordRequest {
    readonly forgetPasswordRequest: ForgetPasswordRequest
}

/**
 * Request parameters for mgtUserProfileForgetPasswordCode operation in UserProfileApi.
 */
export interface UserProfileApiMgtUserProfileForgetPasswordCodeRequest {
    /**
     * Verification code recipient (email or phone)
     */
    readonly recipient: string
}

/**
 * Request parameters for mgtUserProfilePrepareChangeEmail operation in UserProfileApi.
 */
export interface UserProfileApiMgtUserProfilePrepareChangeEmailRequest {
    readonly prepareChangeEmailRequest: PrepareChangeEmailRequest
}

/**
 * Request parameters for mgtUserProfilePrepareChangePhone operation in UserProfileApi.
 */
export interface UserProfileApiMgtUserProfilePrepareChangePhoneRequest {
    readonly prepareChangePhoneRequest: PrepareChangePhoneRequest
}

/**
 * Request parameters for mgtUserProfilePrepareForgetPassword operation in UserProfileApi.
 */
export interface UserProfileApiMgtUserProfilePrepareForgetPasswordRequest {
    readonly prepareForgetPasswordRequest: PrepareForgetPasswordRequest
}

/**
 * UserProfileApi - object-oriented interface
 */
export class UserProfileApi extends BaseAPI {
    /**
     *
     * @summary Update Email
     * @param {UserProfileApiMgtUserProfileChangeEmailRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserProfileChangeEmail(requestParameters: UserProfileApiMgtUserProfileChangeEmailRequest, options?: RawAxiosRequestConfig) {
        return UserProfileApiFp(this.configuration).mgtUserProfileChangeEmail(requestParameters.changeEmailRequest, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Update account information
     * @param {UserProfileApiMgtUserProfileChangeInfoRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserProfileChangeInfo(requestParameters: UserProfileApiMgtUserProfileChangeInfoRequest, options?: RawAxiosRequestConfig) {
        return UserProfileApiFp(this.configuration).mgtUserProfileChangeInfo(requestParameters.mgtUpdateUserInfoRequest, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Update Account password
     * @param {UserProfileApiMgtUserProfileChangePasswordRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserProfileChangePassword(requestParameters: UserProfileApiMgtUserProfileChangePasswordRequest, options?: RawAxiosRequestConfig) {
        return UserProfileApiFp(this.configuration).mgtUserProfileChangePassword(requestParameters.mgtChangePasswordRequest, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Change phone
     * @param {UserProfileApiMgtUserProfileChangePhoneRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserProfileChangePhone(requestParameters: UserProfileApiMgtUserProfileChangePhoneRequest, options?: RawAxiosRequestConfig) {
        return UserProfileApiFp(this.configuration).mgtUserProfileChangePhone(requestParameters.changePhoneRequest, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Forgot password
     * @param {UserProfileApiMgtUserProfileForgetPasswordRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserProfileForgetPassword(requestParameters: UserProfileApiMgtUserProfileForgetPasswordRequest, options?: RawAxiosRequestConfig) {
        return UserProfileApiFp(this.configuration).mgtUserProfileForgetPassword(requestParameters.forgetPasswordRequest, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Send forgot-password verification code
     * @param {UserProfileApiMgtUserProfileForgetPasswordCodeRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserProfileForgetPasswordCode(requestParameters: UserProfileApiMgtUserProfileForgetPasswordCodeRequest, options?: RawAxiosRequestConfig) {
        return UserProfileApiFp(this.configuration).mgtUserProfileForgetPasswordCode(requestParameters.recipient, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Prepare email change
     * @param {UserProfileApiMgtUserProfilePrepareChangeEmailRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserProfilePrepareChangeEmail(requestParameters: UserProfileApiMgtUserProfilePrepareChangeEmailRequest, options?: RawAxiosRequestConfig) {
        return UserProfileApiFp(this.configuration).mgtUserProfilePrepareChangeEmail(requestParameters.prepareChangeEmailRequest, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Prepare phone change
     * @param {UserProfileApiMgtUserProfilePrepareChangePhoneRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserProfilePrepareChangePhone(requestParameters: UserProfileApiMgtUserProfilePrepareChangePhoneRequest, options?: RawAxiosRequestConfig) {
        return UserProfileApiFp(this.configuration).mgtUserProfilePrepareChangePhone(requestParameters.prepareChangePhoneRequest, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Prepare forgot password
     * @param {UserProfileApiMgtUserProfilePrepareForgetPasswordRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserProfilePrepareForgetPassword(requestParameters: UserProfileApiMgtUserProfilePrepareForgetPasswordRequest, options?: RawAxiosRequestConfig) {
        return UserProfileApiFp(this.configuration).mgtUserProfilePrepareForgetPassword(requestParameters.prepareForgetPasswordRequest, options).then((request) => request(this.axios, this.basePath));
    }
}
