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
import type { ApiRestResultListBoundIdpListResult } from '../models';
// @ts-ignore
import type { ApiRestResultPageLoginRecordResult } from '../models';
// @ts-ignore
import type { ChangeEmailRequest } from '../models';
// @ts-ignore
import type { ChangePasswordRequest } from '../models';
// @ts-ignore
import type { ChangePhoneRequest } from '../models';
// @ts-ignore
import type { PrepareChangeEmailRequest } from '../models';
// @ts-ignore
import type { PrepareChangePasswordRequest } from '../models';
// @ts-ignore
import type { PrepareChangePhoneRequest } from '../models';
// @ts-ignore
import type { ResetPasswordRequest } from '../models';
// @ts-ignore
import type { UpdateUserInfoRequest } from '../models';
/**
 * AccountApi - axios parameter creator
 */
export const AccountApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary Change email
         * @param {ChangeEmailRequest} changeEmailRequest
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAccountChangeEmail: async (changeEmailRequest: ChangeEmailRequest, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'changeEmailRequest' is not null or undefined
            assertParamExists('ucAccountChangeEmail', 'changeEmailRequest', changeEmailRequest)
            const localVarPath = `/apis/brainid.tolim.cn/v1/account/change_email`;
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
         * @param {UpdateUserInfoRequest} updateUserInfoRequest
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAccountChangeInfo: async (updateUserInfoRequest: UpdateUserInfoRequest, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'updateUserInfoRequest' is not null or undefined
            assertParamExists('ucAccountChangeInfo', 'updateUserInfoRequest', updateUserInfoRequest)
            const localVarPath = `/apis/brainid.tolim.cn/v1/account/change_info`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(updateUserInfoRequest, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Change account password
         * @param {ChangePasswordRequest} changePasswordRequest
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAccountChangePassword: async (changePasswordRequest: ChangePasswordRequest, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'changePasswordRequest' is not null or undefined
            assertParamExists('ucAccountChangePassword', 'changePasswordRequest', changePasswordRequest)
            const localVarPath = `/apis/brainid.tolim.cn/v1/account/change_password`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(changePasswordRequest, localVarRequestOptions, configuration)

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
        ucAccountChangePhone: async (changePhoneRequest: ChangePhoneRequest, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'changePhoneRequest' is not null or undefined
            assertParamExists('ucAccountChangePhone', 'changePhoneRequest', changePhoneRequest)
            const localVarPath = `/apis/brainid.tolim.cn/v1/account/change_phone`;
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
         * @summary List bound identity providers
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAccountGetBoundIdpList: async (options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/account/bound_idp`;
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
         * @summary Get account login records
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAccountGetLoginRecordList: async (current?: number, pageSize?: number, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/account/login_records`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            if (current !== undefined) {
                localVarQueryParameter['current'] = current;
            }

            if (pageSize !== undefined) {
                localVarQueryParameter['pageSize'] = pageSize;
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
        /**
         *
         * @summary Prepare email change
         * @param {PrepareChangeEmailRequest} prepareChangeEmailRequest
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAccountPrepareChangeEmail: async (prepareChangeEmailRequest: PrepareChangeEmailRequest, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'prepareChangeEmailRequest' is not null or undefined
            assertParamExists('ucAccountPrepareChangeEmail', 'prepareChangeEmailRequest', prepareChangeEmailRequest)
            const localVarPath = `/apis/brainid.tolim.cn/v1/account/prepare_change_email`;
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
         * @summary Prepare password change
         * @param {PrepareChangePasswordRequest} prepareChangePasswordRequest
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAccountPrepareChangePassword: async (prepareChangePasswordRequest: PrepareChangePasswordRequest, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'prepareChangePasswordRequest' is not null or undefined
            assertParamExists('ucAccountPrepareChangePassword', 'prepareChangePasswordRequest', prepareChangePasswordRequest)
            const localVarPath = `/apis/brainid.tolim.cn/v1/account/prepare_change_password`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(prepareChangePasswordRequest, localVarRequestOptions, configuration)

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
        ucAccountPrepareChangePhone: async (prepareChangePhoneRequest: PrepareChangePhoneRequest, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'prepareChangePhoneRequest' is not null or undefined
            assertParamExists('ucAccountPrepareChangePhone', 'prepareChangePhoneRequest', prepareChangePhoneRequest)
            const localVarPath = `/apis/brainid.tolim.cn/v1/account/prepare_change_phone`;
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
         * @summary Reset account password with the current password
         * @param {ResetPasswordRequest} resetPasswordRequest
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAccountResetPassword: async (resetPasswordRequest: ResetPasswordRequest, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'resetPasswordRequest' is not null or undefined
            assertParamExists('ucAccountResetPassword', 'resetPasswordRequest', resetPasswordRequest)
            const localVarPath = `/apis/brainid.tolim.cn/v1/account/reset_password`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(resetPasswordRequest, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Unbind identity provider account
         * @param {string} id IDP ID
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAccountUnbindIdp: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('ucAccountUnbindIdp', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/account/unbind_idp/{id}`
                .replace('{id}', encodeURIComponent(String(id)));
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'DELETE', ...baseOptions, ...options};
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
    }
};

/**
 * AccountApi - functional programming interface
 */
export const AccountApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = AccountApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary Change email
         * @param {ChangeEmailRequest} changeEmailRequest
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async ucAccountChangeEmail(changeEmailRequest: ChangeEmailRequest, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.ucAccountChangeEmail(changeEmailRequest, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AccountApi.ucAccountChangeEmail']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Update account information
         * @param {UpdateUserInfoRequest} updateUserInfoRequest
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async ucAccountChangeInfo(updateUserInfoRequest: UpdateUserInfoRequest, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.ucAccountChangeInfo(updateUserInfoRequest, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AccountApi.ucAccountChangeInfo']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Change account password
         * @param {ChangePasswordRequest} changePasswordRequest
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async ucAccountChangePassword(changePasswordRequest: ChangePasswordRequest, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.ucAccountChangePassword(changePasswordRequest, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AccountApi.ucAccountChangePassword']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Change phone
         * @param {ChangePhoneRequest} changePhoneRequest
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async ucAccountChangePhone(changePhoneRequest: ChangePhoneRequest, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.ucAccountChangePhone(changePhoneRequest, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AccountApi.ucAccountChangePhone']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary List bound identity providers
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async ucAccountGetBoundIdpList(options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultListBoundIdpListResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.ucAccountGetBoundIdpList(options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AccountApi.ucAccountGetBoundIdpList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get account login records
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async ucAccountGetLoginRecordList(current?: number, pageSize?: number, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultPageLoginRecordResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.ucAccountGetLoginRecordList(current, pageSize, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AccountApi.ucAccountGetLoginRecordList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Prepare email change
         * @param {PrepareChangeEmailRequest} prepareChangeEmailRequest
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async ucAccountPrepareChangeEmail(prepareChangeEmailRequest: PrepareChangeEmailRequest, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.ucAccountPrepareChangeEmail(prepareChangeEmailRequest, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AccountApi.ucAccountPrepareChangeEmail']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Prepare password change
         * @param {PrepareChangePasswordRequest} prepareChangePasswordRequest
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async ucAccountPrepareChangePassword(prepareChangePasswordRequest: PrepareChangePasswordRequest, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.ucAccountPrepareChangePassword(prepareChangePasswordRequest, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AccountApi.ucAccountPrepareChangePassword']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Prepare phone change
         * @param {PrepareChangePhoneRequest} prepareChangePhoneRequest
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async ucAccountPrepareChangePhone(prepareChangePhoneRequest: PrepareChangePhoneRequest, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.ucAccountPrepareChangePhone(prepareChangePhoneRequest, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AccountApi.ucAccountPrepareChangePhone']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Reset account password with the current password
         * @param {ResetPasswordRequest} resetPasswordRequest
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async ucAccountResetPassword(resetPasswordRequest: ResetPasswordRequest, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.ucAccountResetPassword(resetPasswordRequest, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AccountApi.ucAccountResetPassword']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Unbind identity provider account
         * @param {string} id IDP ID
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async ucAccountUnbindIdp(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.ucAccountUnbindIdp(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['AccountApi.ucAccountUnbindIdp']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * AccountApi - factory interface
 */
export const AccountApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = AccountApiFp(configuration)
    return {
        /**
         *
         * @summary Change email
         * @param {AccountApiUcAccountChangeEmailRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAccountChangeEmail(requestParameters: AccountApiUcAccountChangeEmailRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.ucAccountChangeEmail(requestParameters.changeEmailRequest, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Update account information
         * @param {AccountApiUcAccountChangeInfoRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAccountChangeInfo(requestParameters: AccountApiUcAccountChangeInfoRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.ucAccountChangeInfo(requestParameters.updateUserInfoRequest, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Change account password
         * @param {AccountApiUcAccountChangePasswordRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAccountChangePassword(requestParameters: AccountApiUcAccountChangePasswordRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.ucAccountChangePassword(requestParameters.changePasswordRequest, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Change phone
         * @param {AccountApiUcAccountChangePhoneRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAccountChangePhone(requestParameters: AccountApiUcAccountChangePhoneRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.ucAccountChangePhone(requestParameters.changePhoneRequest, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary List bound identity providers
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAccountGetBoundIdpList(options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultListBoundIdpListResult> {
            return localVarFp.ucAccountGetBoundIdpList(options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get account login records
         * @param {AccountApiUcAccountGetLoginRecordListRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAccountGetLoginRecordList(requestParameters: AccountApiUcAccountGetLoginRecordListRequest = {}, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultPageLoginRecordResult> {
            return localVarFp.ucAccountGetLoginRecordList(requestParameters.current, requestParameters.pageSize, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Prepare email change
         * @param {AccountApiUcAccountPrepareChangeEmailRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAccountPrepareChangeEmail(requestParameters: AccountApiUcAccountPrepareChangeEmailRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.ucAccountPrepareChangeEmail(requestParameters.prepareChangeEmailRequest, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Prepare password change
         * @param {AccountApiUcAccountPrepareChangePasswordRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAccountPrepareChangePassword(requestParameters: AccountApiUcAccountPrepareChangePasswordRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.ucAccountPrepareChangePassword(requestParameters.prepareChangePasswordRequest, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Prepare phone change
         * @param {AccountApiUcAccountPrepareChangePhoneRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAccountPrepareChangePhone(requestParameters: AccountApiUcAccountPrepareChangePhoneRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.ucAccountPrepareChangePhone(requestParameters.prepareChangePhoneRequest, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Reset account password with the current password
         * @param {AccountApiUcAccountResetPasswordRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAccountResetPassword(requestParameters: AccountApiUcAccountResetPasswordRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.ucAccountResetPassword(requestParameters.resetPasswordRequest, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Unbind identity provider account
         * @param {AccountApiUcAccountUnbindIdpRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        ucAccountUnbindIdp(requestParameters: AccountApiUcAccountUnbindIdpRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.ucAccountUnbindIdp(requestParameters.id, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for ucAccountChangeEmail operation in AccountApi.
 */
export interface AccountApiUcAccountChangeEmailRequest {
    readonly changeEmailRequest: ChangeEmailRequest
}

/**
 * Request parameters for ucAccountChangeInfo operation in AccountApi.
 */
export interface AccountApiUcAccountChangeInfoRequest {
    readonly updateUserInfoRequest: UpdateUserInfoRequest
}

/**
 * Request parameters for ucAccountChangePassword operation in AccountApi.
 */
export interface AccountApiUcAccountChangePasswordRequest {
    readonly changePasswordRequest: ChangePasswordRequest
}

/**
 * Request parameters for ucAccountChangePhone operation in AccountApi.
 */
export interface AccountApiUcAccountChangePhoneRequest {
    readonly changePhoneRequest: ChangePhoneRequest
}

/**
 * Request parameters for ucAccountGetLoginRecordList operation in AccountApi.
 */
export interface AccountApiUcAccountGetLoginRecordListRequest {
    /**
     * Current page, defaults to the first page
     */
    readonly current?: number

    /**
     * Page size, defaults to ten
     */
    readonly pageSize?: number
}

/**
 * Request parameters for ucAccountPrepareChangeEmail operation in AccountApi.
 */
export interface AccountApiUcAccountPrepareChangeEmailRequest {
    readonly prepareChangeEmailRequest: PrepareChangeEmailRequest
}

/**
 * Request parameters for ucAccountPrepareChangePassword operation in AccountApi.
 */
export interface AccountApiUcAccountPrepareChangePasswordRequest {
    readonly prepareChangePasswordRequest: PrepareChangePasswordRequest
}

/**
 * Request parameters for ucAccountPrepareChangePhone operation in AccountApi.
 */
export interface AccountApiUcAccountPrepareChangePhoneRequest {
    readonly prepareChangePhoneRequest: PrepareChangePhoneRequest
}

/**
 * Request parameters for ucAccountResetPassword operation in AccountApi.
 */
export interface AccountApiUcAccountResetPasswordRequest {
    readonly resetPasswordRequest: ResetPasswordRequest
}

/**
 * Request parameters for ucAccountUnbindIdp operation in AccountApi.
 */
export interface AccountApiUcAccountUnbindIdpRequest {
    /**
     * IDP ID
     */
    readonly id: string
}

/**
 * AccountApi - object-oriented interface
 */
export class AccountApi extends BaseAPI {
    /**
     *
     * @summary Change email
     * @param {AccountApiUcAccountChangeEmailRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public ucAccountChangeEmail(requestParameters: AccountApiUcAccountChangeEmailRequest, options?: RawAxiosRequestConfig) {
        return AccountApiFp(this.configuration).ucAccountChangeEmail(requestParameters.changeEmailRequest, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Update account information
     * @param {AccountApiUcAccountChangeInfoRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public ucAccountChangeInfo(requestParameters: AccountApiUcAccountChangeInfoRequest, options?: RawAxiosRequestConfig) {
        return AccountApiFp(this.configuration).ucAccountChangeInfo(requestParameters.updateUserInfoRequest, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Change account password
     * @param {AccountApiUcAccountChangePasswordRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public ucAccountChangePassword(requestParameters: AccountApiUcAccountChangePasswordRequest, options?: RawAxiosRequestConfig) {
        return AccountApiFp(this.configuration).ucAccountChangePassword(requestParameters.changePasswordRequest, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Change phone
     * @param {AccountApiUcAccountChangePhoneRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public ucAccountChangePhone(requestParameters: AccountApiUcAccountChangePhoneRequest, options?: RawAxiosRequestConfig) {
        return AccountApiFp(this.configuration).ucAccountChangePhone(requestParameters.changePhoneRequest, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary List bound identity providers
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public ucAccountGetBoundIdpList(options?: RawAxiosRequestConfig) {
        return AccountApiFp(this.configuration).ucAccountGetBoundIdpList(options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get account login records
     * @param {AccountApiUcAccountGetLoginRecordListRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public ucAccountGetLoginRecordList(requestParameters: AccountApiUcAccountGetLoginRecordListRequest = {}, options?: RawAxiosRequestConfig) {
        return AccountApiFp(this.configuration).ucAccountGetLoginRecordList(requestParameters.current, requestParameters.pageSize, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Prepare email change
     * @param {AccountApiUcAccountPrepareChangeEmailRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public ucAccountPrepareChangeEmail(requestParameters: AccountApiUcAccountPrepareChangeEmailRequest, options?: RawAxiosRequestConfig) {
        return AccountApiFp(this.configuration).ucAccountPrepareChangeEmail(requestParameters.prepareChangeEmailRequest, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Prepare password change
     * @param {AccountApiUcAccountPrepareChangePasswordRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public ucAccountPrepareChangePassword(requestParameters: AccountApiUcAccountPrepareChangePasswordRequest, options?: RawAxiosRequestConfig) {
        return AccountApiFp(this.configuration).ucAccountPrepareChangePassword(requestParameters.prepareChangePasswordRequest, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Prepare phone change
     * @param {AccountApiUcAccountPrepareChangePhoneRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public ucAccountPrepareChangePhone(requestParameters: AccountApiUcAccountPrepareChangePhoneRequest, options?: RawAxiosRequestConfig) {
        return AccountApiFp(this.configuration).ucAccountPrepareChangePhone(requestParameters.prepareChangePhoneRequest, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Reset account password with the current password
     * @param {AccountApiUcAccountResetPasswordRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public ucAccountResetPassword(requestParameters: AccountApiUcAccountResetPasswordRequest, options?: RawAxiosRequestConfig) {
        return AccountApiFp(this.configuration).ucAccountResetPassword(requestParameters.resetPasswordRequest, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Unbind identity provider account
     * @param {AccountApiUcAccountUnbindIdpRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public ucAccountUnbindIdp(requestParameters: AccountApiUcAccountUnbindIdpRequest, options?: RawAxiosRequestConfig) {
        return AccountApiFp(this.configuration).ucAccountUnbindIdp(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }
}
