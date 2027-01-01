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
import type { AdminRoleCreateParam } from '../models';
// @ts-ignore
import type { AdminRoleUpdateParam } from '../models';
// @ts-ignore
import type { AdministratorAssignRolesParam } from '../models';
// @ts-ignore
import type { AdministratorCreateParam } from '../models';
// @ts-ignore
import type { AdministratorResetPasswordParam } from '../models';
// @ts-ignore
import type { AdministratorUpdateParam } from '../models';
// @ts-ignore
import type { ApiRestResultAdminCurrentPermissionResult } from '../models';
// @ts-ignore
import type { ApiRestResultAdminRoleResult } from '../models';
// @ts-ignore
import type { ApiRestResultAdministratorResult } from '../models';
// @ts-ignore
import type { ApiRestResultBoolean } from '../models';
// @ts-ignore
import type { ApiRestResultListAdminPermissionGroupResult } from '../models';
// @ts-ignore
import type { ApiRestResultPageAdministratorListResult } from '../models';
// @ts-ignore
import type { ApiRestResultPageAdminRoleResult } from '../models';
// @ts-ignore
import type { Filter } from '../models';
// @ts-ignore
import type { Sort } from '../models';
/**
 * SystemAdministratorApi - axios parameter creator
 */
export const SystemAdministratorApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary Parameter validation
         * @param {MgtAdministratorAdministratorParamCheckTypeEnum} type Validation type
         * @param {string} value Value
         * @param {string} id ID
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorAdministratorParamCheck: async (type: MgtAdministratorAdministratorParamCheckTypeEnum, value: string, id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'type' is not null or undefined
            assertParamExists('mgtAdministratorAdministratorParamCheck', 'type', type)
            // verify required parameter 'value' is not null or undefined
            assertParamExists('mgtAdministratorAdministratorParamCheck', 'value', value)
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtAdministratorAdministratorParamCheck', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/administrator/param_check`;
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

            if (value !== undefined) {
                localVarQueryParameter['value'] = value;
            }

            if (id !== undefined) {
                localVarQueryParameter['id'] = id;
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
         * @summary Create Administrator
         * @param {AdministratorCreateParam} administratorCreateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorCreateAdministrator: async (administratorCreateParam: AdministratorCreateParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'administratorCreateParam' is not null or undefined
            assertParamExists('mgtAdministratorCreateAdministrator', 'administratorCreateParam', administratorCreateParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/administrator/create`;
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
            localVarHeaderParameter['Accept'] = 'application/json';

            setSearchParams(localVarUrlObj, localVarQueryParameter);
            let headersFromBaseOptions = baseOptions && baseOptions.headers ? baseOptions.headers : {};
            localVarRequestOptions.headers = {...localVarHeaderParameter, ...headersFromBaseOptions, ...options.headers};
            localVarRequestOptions.data = serializeDataIfNeeded(administratorCreateParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Delete Administrator
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorDeleteAdministrator: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtAdministratorDeleteAdministrator', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/administrator/delete/{id}`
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
         * @summary Disable Administrator
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorDisableAdministrator: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtAdministratorDisableAdministrator', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/administrator/disable/{id}`
                .replace('{id}', encodeURIComponent(String(id)));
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
         * @summary Enable Administrator
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorEnableAdministrator: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtAdministratorEnableAdministrator', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/administrator/enable/{id}`
                .replace('{id}', encodeURIComponent(String(id)));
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
         * @summary Get administrator details
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorGetAdministrator: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtAdministratorGetAdministrator', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/administrator/get/{id}`
                .replace('{id}', encodeURIComponent(String(id)));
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
         * @summary Get administrator list
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {string} [username] Username
         * @param {string} [phone] Phone number
         * @param {string} [email] Email address
         * @param {string} [fullName] Full name
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorGetAdministratorList: async (current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, username?: string, phone?: string, email?: string, fullName?: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/administrator/list`;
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

            if (sorts) {
                localVarQueryParameter['sorts'] = sorts;
            }

            if (filters) {
                localVarQueryParameter['filters'] = filters;
            }

            if (username !== undefined) {
                localVarQueryParameter['username'] = username;
            }

            if (phone !== undefined) {
                localVarQueryParameter['phone'] = phone;
            }

            if (email !== undefined) {
                localVarQueryParameter['email'] = email;
            }

            if (fullName !== undefined) {
                localVarQueryParameter['fullName'] = fullName;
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
         * @summary Reset administrator password
         * @param {AdministratorResetPasswordParam} administratorResetPasswordParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorResetAdministratorPassword: async (administratorResetPasswordParam: AdministratorResetPasswordParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'administratorResetPasswordParam' is not null or undefined
            assertParamExists('mgtAdministratorResetAdministratorPassword', 'administratorResetPasswordParam', administratorResetPasswordParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/administrator/reset_password`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(administratorResetPasswordParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Update Administrator
         * @param {AdministratorUpdateParam} administratorUpdateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorUpdateAdministrator: async (administratorUpdateParam: AdministratorUpdateParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'administratorUpdateParam' is not null or undefined
            assertParamExists('mgtAdministratorUpdateAdministrator', 'administratorUpdateParam', administratorUpdateParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/administrator/update`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(administratorUpdateParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary List administrator roles
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {string} [name] Role name
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorGetRoleList: async (current?: number, pageSize?: number, name?: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/administrator/role/list`;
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

            if (name !== undefined) {
                localVarQueryParameter['name'] = name;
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
         * @summary Get administrator role
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorGetRole: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtAdministratorGetRole', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/administrator/role/get/{id}`
                .replace('{id}', encodeURIComponent(String(id)));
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
         * @summary Create administrator role
         * @param {AdminRoleCreateParam} adminRoleCreateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorCreateRole: async (adminRoleCreateParam: AdminRoleCreateParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'adminRoleCreateParam' is not null or undefined
            assertParamExists('mgtAdministratorCreateRole', 'adminRoleCreateParam', adminRoleCreateParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/administrator/role/create`;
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
            localVarHeaderParameter['Accept'] = 'application/json';

            setSearchParams(localVarUrlObj, localVarQueryParameter);
            let headersFromBaseOptions = baseOptions && baseOptions.headers ? baseOptions.headers : {};
            localVarRequestOptions.headers = {...localVarHeaderParameter, ...headersFromBaseOptions, ...options.headers};
            localVarRequestOptions.data = serializeDataIfNeeded(adminRoleCreateParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Update administrator role
         * @param {string} id
         * @param {AdminRoleUpdateParam} adminRoleUpdateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorUpdateRole: async (id: string, adminRoleUpdateParam: AdminRoleUpdateParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtAdministratorUpdateRole', 'id', id)
            // verify required parameter 'adminRoleUpdateParam' is not null or undefined
            assertParamExists('mgtAdministratorUpdateRole', 'adminRoleUpdateParam', adminRoleUpdateParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/administrator/role/update/{id}`
                .replace('{id}', encodeURIComponent(String(id)));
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
            localVarHeaderParameter['Accept'] = 'application/json';

            setSearchParams(localVarUrlObj, localVarQueryParameter);
            let headersFromBaseOptions = baseOptions && baseOptions.headers ? baseOptions.headers : {};
            localVarRequestOptions.headers = {...localVarHeaderParameter, ...headersFromBaseOptions, ...options.headers};
            localVarRequestOptions.data = serializeDataIfNeeded(adminRoleUpdateParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Delete administrator role
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorDeleteRole: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtAdministratorDeleteRole', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/administrator/role/delete/{id}`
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
         * @summary Enable administrator role
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorEnableRole: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtAdministratorEnableRole', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/administrator/role/enable/{id}`
                .replace('{id}', encodeURIComponent(String(id)));
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'POST', ...baseOptions, ...options};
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
         * @summary Disable administrator role
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorDisableRole: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtAdministratorDisableRole', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/administrator/role/disable/{id}`
                .replace('{id}', encodeURIComponent(String(id)));
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'POST', ...baseOptions, ...options};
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
         * @summary List administrator permissions
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorGetPermissionList: async (options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/administrator/permission/list`;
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
         * @summary Get current administrator permissions
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorGetCurrentPermissions: async (options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/administrator/current`;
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
         * @summary Assign administrator roles
         * @param {AdministratorAssignRolesParam} administratorAssignRolesParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorAssignRoles: async (administratorAssignRolesParam: AdministratorAssignRolesParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'administratorAssignRolesParam' is not null or undefined
            assertParamExists('mgtAdministratorAssignRoles', 'administratorAssignRolesParam', administratorAssignRolesParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/setting/administrator/assign_roles`;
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
            localVarHeaderParameter['Accept'] = 'application/json';

            setSearchParams(localVarUrlObj, localVarQueryParameter);
            let headersFromBaseOptions = baseOptions && baseOptions.headers ? baseOptions.headers : {};
            localVarRequestOptions.headers = {...localVarHeaderParameter, ...headersFromBaseOptions, ...options.headers};
            localVarRequestOptions.data = serializeDataIfNeeded(administratorAssignRolesParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
    }
};

/**
 * SystemAdministratorApi - functional programming interface
 */
export const SystemAdministratorApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = SystemAdministratorApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary Parameter validation
         * @param {MgtAdministratorAdministratorParamCheckTypeEnum} type Validation type
         * @param {string} value Value
         * @param {string} id ID
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAdministratorAdministratorParamCheck(type: MgtAdministratorAdministratorParamCheckTypeEnum, value: string, id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAdministratorAdministratorParamCheck(type, value, id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SystemAdministratorApi.mgtAdministratorAdministratorParamCheck']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Create Administrator
         * @param {AdministratorCreateParam} administratorCreateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAdministratorCreateAdministrator(administratorCreateParam: AdministratorCreateParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAdministratorCreateAdministrator(administratorCreateParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SystemAdministratorApi.mgtAdministratorCreateAdministrator']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Delete Administrator
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAdministratorDeleteAdministrator(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAdministratorDeleteAdministrator(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SystemAdministratorApi.mgtAdministratorDeleteAdministrator']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Disable Administrator
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAdministratorDisableAdministrator(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAdministratorDisableAdministrator(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SystemAdministratorApi.mgtAdministratorDisableAdministrator']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Enable Administrator
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAdministratorEnableAdministrator(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAdministratorEnableAdministrator(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SystemAdministratorApi.mgtAdministratorEnableAdministrator']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get administrator details
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAdministratorGetAdministrator(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultAdministratorResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAdministratorGetAdministrator(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SystemAdministratorApi.mgtAdministratorGetAdministrator']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get administrator list
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {string} [username] Username
         * @param {string} [phone] Phone number
         * @param {string} [email] Email address
         * @param {string} [fullName] Full name
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAdministratorGetAdministratorList(current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, username?: string, phone?: string, email?: string, fullName?: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultPageAdministratorListResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAdministratorGetAdministratorList(current, pageSize, sorts, filters, username, phone, email, fullName, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SystemAdministratorApi.mgtAdministratorGetAdministratorList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Reset administrator password
         * @param {AdministratorResetPasswordParam} administratorResetPasswordParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAdministratorResetAdministratorPassword(administratorResetPasswordParam: AdministratorResetPasswordParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAdministratorResetAdministratorPassword(administratorResetPasswordParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SystemAdministratorApi.mgtAdministratorResetAdministratorPassword']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Update Administrator
         * @param {AdministratorUpdateParam} administratorUpdateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAdministratorUpdateAdministrator(administratorUpdateParam: AdministratorUpdateParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAdministratorUpdateAdministrator(administratorUpdateParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SystemAdministratorApi.mgtAdministratorUpdateAdministrator']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary List administrator roles
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {string} [name] Role name
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAdministratorGetRoleList(current?: number, pageSize?: number, name?: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultPageAdminRoleResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAdministratorGetRoleList(current, pageSize, name, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SystemAdministratorApi.mgtAdministratorGetRoleList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get administrator role
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAdministratorGetRole(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultAdminRoleResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAdministratorGetRole(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SystemAdministratorApi.mgtAdministratorGetRole']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Create administrator role
         * @param {AdminRoleCreateParam} adminRoleCreateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAdministratorCreateRole(adminRoleCreateParam: AdminRoleCreateParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultAdminRoleResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAdministratorCreateRole(adminRoleCreateParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SystemAdministratorApi.mgtAdministratorCreateRole']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Update administrator role
         * @param {string} id
         * @param {AdminRoleUpdateParam} adminRoleUpdateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAdministratorUpdateRole(id: string, adminRoleUpdateParam: AdminRoleUpdateParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultAdminRoleResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAdministratorUpdateRole(id, adminRoleUpdateParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SystemAdministratorApi.mgtAdministratorUpdateRole']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Delete administrator role
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAdministratorDeleteRole(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAdministratorDeleteRole(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SystemAdministratorApi.mgtAdministratorDeleteRole']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Enable administrator role
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAdministratorEnableRole(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAdministratorEnableRole(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SystemAdministratorApi.mgtAdministratorEnableRole']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Disable administrator role
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAdministratorDisableRole(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAdministratorDisableRole(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SystemAdministratorApi.mgtAdministratorDisableRole']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary List administrator permissions
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAdministratorGetPermissionList(options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultListAdminPermissionGroupResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAdministratorGetPermissionList(options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SystemAdministratorApi.mgtAdministratorGetPermissionList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get current administrator permissions
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAdministratorGetCurrentPermissions(options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultAdminCurrentPermissionResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAdministratorGetCurrentPermissions(options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SystemAdministratorApi.mgtAdministratorGetCurrentPermissions']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Assign administrator roles
         * @param {AdministratorAssignRolesParam} administratorAssignRolesParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtAdministratorAssignRoles(administratorAssignRolesParam: AdministratorAssignRolesParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtAdministratorAssignRoles(administratorAssignRolesParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SystemAdministratorApi.mgtAdministratorAssignRoles']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * SystemAdministratorApi - factory interface
 */
export const SystemAdministratorApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = SystemAdministratorApiFp(configuration)
    return {
        /**
         *
         * @summary Parameter validation
         * @param {SystemAdministratorApiMgtAdministratorAdministratorParamCheckRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorAdministratorParamCheck(requestParameters: SystemAdministratorApiMgtAdministratorAdministratorParamCheckRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtAdministratorAdministratorParamCheck(requestParameters.type, requestParameters.value, requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Create Administrator
         * @param {SystemAdministratorApiMgtAdministratorCreateAdministratorRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorCreateAdministrator(requestParameters: SystemAdministratorApiMgtAdministratorCreateAdministratorRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtAdministratorCreateAdministrator(requestParameters.administratorCreateParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Delete Administrator
         * @param {SystemAdministratorApiMgtAdministratorDeleteAdministratorRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorDeleteAdministrator(requestParameters: SystemAdministratorApiMgtAdministratorDeleteAdministratorRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtAdministratorDeleteAdministrator(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Disable Administrator
         * @param {SystemAdministratorApiMgtAdministratorDisableAdministratorRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorDisableAdministrator(requestParameters: SystemAdministratorApiMgtAdministratorDisableAdministratorRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtAdministratorDisableAdministrator(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Enable Administrator
         * @param {SystemAdministratorApiMgtAdministratorEnableAdministratorRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorEnableAdministrator(requestParameters: SystemAdministratorApiMgtAdministratorEnableAdministratorRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtAdministratorEnableAdministrator(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get administrator details
         * @param {SystemAdministratorApiMgtAdministratorGetAdministratorRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorGetAdministrator(requestParameters: SystemAdministratorApiMgtAdministratorGetAdministratorRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultAdministratorResult> {
            return localVarFp.mgtAdministratorGetAdministrator(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get administrator list
         * @param {SystemAdministratorApiMgtAdministratorGetAdministratorListRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorGetAdministratorList(requestParameters: SystemAdministratorApiMgtAdministratorGetAdministratorListRequest = {}, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultPageAdministratorListResult> {
            return localVarFp.mgtAdministratorGetAdministratorList(requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, requestParameters.username, requestParameters.phone, requestParameters.email, requestParameters.fullName, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Reset administrator password
         * @param {SystemAdministratorApiMgtAdministratorResetAdministratorPasswordRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorResetAdministratorPassword(requestParameters: SystemAdministratorApiMgtAdministratorResetAdministratorPasswordRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtAdministratorResetAdministratorPassword(requestParameters.administratorResetPasswordParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Update Administrator
         * @param {SystemAdministratorApiMgtAdministratorUpdateAdministratorRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorUpdateAdministrator(requestParameters: SystemAdministratorApiMgtAdministratorUpdateAdministratorRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtAdministratorUpdateAdministrator(requestParameters.administratorUpdateParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary List administrator roles
         * @param {SystemAdministratorApiMgtAdministratorGetRoleListRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorGetRoleList(requestParameters: SystemAdministratorApiMgtAdministratorGetRoleListRequest = {}, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultPageAdminRoleResult> {
            return localVarFp.mgtAdministratorGetRoleList(requestParameters.current, requestParameters.pageSize, requestParameters.name, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get administrator role
         * @param {SystemAdministratorApiMgtAdministratorGetRoleRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorGetRole(requestParameters: SystemAdministratorApiMgtAdministratorGetRoleRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultAdminRoleResult> {
            return localVarFp.mgtAdministratorGetRole(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Create administrator role
         * @param {SystemAdministratorApiMgtAdministratorCreateRoleRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorCreateRole(requestParameters: SystemAdministratorApiMgtAdministratorCreateRoleRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultAdminRoleResult> {
            return localVarFp.mgtAdministratorCreateRole(requestParameters.adminRoleCreateParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Update administrator role
         * @param {SystemAdministratorApiMgtAdministratorUpdateRoleRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorUpdateRole(requestParameters: SystemAdministratorApiMgtAdministratorUpdateRoleRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultAdminRoleResult> {
            return localVarFp.mgtAdministratorUpdateRole(requestParameters.id, requestParameters.adminRoleUpdateParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Delete administrator role
         * @param {SystemAdministratorApiMgtAdministratorDeleteRoleRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorDeleteRole(requestParameters: SystemAdministratorApiMgtAdministratorDeleteRoleRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtAdministratorDeleteRole(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Enable administrator role
         * @param {SystemAdministratorApiMgtAdministratorEnableRoleRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorEnableRole(requestParameters: SystemAdministratorApiMgtAdministratorEnableRoleRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtAdministratorEnableRole(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Disable administrator role
         * @param {SystemAdministratorApiMgtAdministratorDisableRoleRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorDisableRole(requestParameters: SystemAdministratorApiMgtAdministratorDisableRoleRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtAdministratorDisableRole(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary List administrator permissions
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorGetPermissionList(options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultListAdminPermissionGroupResult> {
            return localVarFp.mgtAdministratorGetPermissionList(options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get current administrator permissions
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorGetCurrentPermissions(options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultAdminCurrentPermissionResult> {
            return localVarFp.mgtAdministratorGetCurrentPermissions(options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Assign administrator roles
         * @param {SystemAdministratorApiMgtAdministratorAssignRolesRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtAdministratorAssignRoles(requestParameters: SystemAdministratorApiMgtAdministratorAssignRolesRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtAdministratorAssignRoles(requestParameters.administratorAssignRolesParam, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for mgtAdministratorAdministratorParamCheck operation in SystemAdministratorApi.
 */
export interface SystemAdministratorApiMgtAdministratorAdministratorParamCheckRequest {
    /**
     * Validation type
     */
    readonly type: MgtAdministratorAdministratorParamCheckTypeEnum

    /**
     * Value
     */
    readonly value: string

    /**
     * ID
     */
    readonly id: string
}

/**
 * Request parameters for mgtAdministratorCreateAdministrator operation in SystemAdministratorApi.
 */
export interface SystemAdministratorApiMgtAdministratorCreateAdministratorRequest {
    readonly administratorCreateParam: AdministratorCreateParam
}

/**
 * Request parameters for mgtAdministratorDeleteAdministrator operation in SystemAdministratorApi.
 */
export interface SystemAdministratorApiMgtAdministratorDeleteAdministratorRequest {
    readonly id: string
}

/**
 * Request parameters for mgtAdministratorDisableAdministrator operation in SystemAdministratorApi.
 */
export interface SystemAdministratorApiMgtAdministratorDisableAdministratorRequest {
    readonly id: string
}

/**
 * Request parameters for mgtAdministratorEnableAdministrator operation in SystemAdministratorApi.
 */
export interface SystemAdministratorApiMgtAdministratorEnableAdministratorRequest {
    readonly id: string
}

/**
 * Request parameters for mgtAdministratorGetAdministrator operation in SystemAdministratorApi.
 */
export interface SystemAdministratorApiMgtAdministratorGetAdministratorRequest {
    readonly id: string
}

/**
 * Request parameters for mgtAdministratorGetAdministratorList operation in SystemAdministratorApi.
 */
export interface SystemAdministratorApiMgtAdministratorGetAdministratorListRequest {
    /**
     * Current page, defaults to the first page
     */
    readonly current?: number

    /**
     * Page size, defaults to ten
     */
    readonly pageSize?: number

    /**
     * Sort
     */
    readonly sorts?: Array<Sort>

    /**
     * Filter
     */
    readonly filters?: Array<Filter>

    /**
     * Username
     */
    readonly username?: string

    /**
     * Phone number
     */
    readonly phone?: string

    /**
     * Email address
     */
    readonly email?: string
    /**
     * Full name
     */
    readonly fullName?: string
}

/**
 * Request parameters for mgtAdministratorResetAdministratorPassword operation in SystemAdministratorApi.
 */
export interface SystemAdministratorApiMgtAdministratorResetAdministratorPasswordRequest {
    readonly administratorResetPasswordParam: AdministratorResetPasswordParam
}

/**
 * Request parameters for mgtAdministratorUpdateAdministrator operation in SystemAdministratorApi.
 */
export interface SystemAdministratorApiMgtAdministratorUpdateAdministratorRequest {
    readonly administratorUpdateParam: AdministratorUpdateParam
}

/**
 * Request parameters for mgtAdministratorGetRoleList operation in SystemAdministratorApi.
 */
export interface SystemAdministratorApiMgtAdministratorGetRoleListRequest {
    /**
     * Current page, defaults to the first page
     */
    readonly current?: number

    /**
     * Page size, defaults to ten
     */
    readonly pageSize?: number

    /**
     * Role name
     */
    readonly name?: string
}

/**
 * Request parameters for mgtAdministratorGetRole operation in SystemAdministratorApi.
 */
export interface SystemAdministratorApiMgtAdministratorGetRoleRequest {
    readonly id: string
}

/**
 * Request parameters for mgtAdministratorCreateRole operation in SystemAdministratorApi.
 */
export interface SystemAdministratorApiMgtAdministratorCreateRoleRequest {
    readonly adminRoleCreateParam: AdminRoleCreateParam
}

/**
 * Request parameters for mgtAdministratorUpdateRole operation in SystemAdministratorApi.
 */
export interface SystemAdministratorApiMgtAdministratorUpdateRoleRequest {
    readonly id: string

    readonly adminRoleUpdateParam: AdminRoleUpdateParam
}

/**
 * Request parameters for mgtAdministratorDeleteRole operation in SystemAdministratorApi.
 */
export interface SystemAdministratorApiMgtAdministratorDeleteRoleRequest {
    readonly id: string
}

/**
 * Request parameters for mgtAdministratorEnableRole operation in SystemAdministratorApi.
 */
export interface SystemAdministratorApiMgtAdministratorEnableRoleRequest {
    readonly id: string
}

/**
 * Request parameters for mgtAdministratorDisableRole operation in SystemAdministratorApi.
 */
export interface SystemAdministratorApiMgtAdministratorDisableRoleRequest {
    readonly id: string
}

/**
 * Request parameters for mgtAdministratorAssignRoles operation in SystemAdministratorApi.
 */
export interface SystemAdministratorApiMgtAdministratorAssignRolesRequest {
    readonly administratorAssignRolesParam: AdministratorAssignRolesParam
}

/**
 * SystemAdministratorApi - object-oriented interface
 */
export class SystemAdministratorApi extends BaseAPI {
    /**
     *
     * @summary Parameter validation
     * @param {SystemAdministratorApiMgtAdministratorAdministratorParamCheckRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAdministratorAdministratorParamCheck(requestParameters: SystemAdministratorApiMgtAdministratorAdministratorParamCheckRequest, options?: RawAxiosRequestConfig) {
        return SystemAdministratorApiFp(this.configuration).mgtAdministratorAdministratorParamCheck(requestParameters.type, requestParameters.value, requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Create Administrator
     * @param {SystemAdministratorApiMgtAdministratorCreateAdministratorRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAdministratorCreateAdministrator(requestParameters: SystemAdministratorApiMgtAdministratorCreateAdministratorRequest, options?: RawAxiosRequestConfig) {
        return SystemAdministratorApiFp(this.configuration).mgtAdministratorCreateAdministrator(requestParameters.administratorCreateParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Delete Administrator
     * @param {SystemAdministratorApiMgtAdministratorDeleteAdministratorRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAdministratorDeleteAdministrator(requestParameters: SystemAdministratorApiMgtAdministratorDeleteAdministratorRequest, options?: RawAxiosRequestConfig) {
        return SystemAdministratorApiFp(this.configuration).mgtAdministratorDeleteAdministrator(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Disable Administrator
     * @param {SystemAdministratorApiMgtAdministratorDisableAdministratorRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAdministratorDisableAdministrator(requestParameters: SystemAdministratorApiMgtAdministratorDisableAdministratorRequest, options?: RawAxiosRequestConfig) {
        return SystemAdministratorApiFp(this.configuration).mgtAdministratorDisableAdministrator(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Enable Administrator
     * @param {SystemAdministratorApiMgtAdministratorEnableAdministratorRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAdministratorEnableAdministrator(requestParameters: SystemAdministratorApiMgtAdministratorEnableAdministratorRequest, options?: RawAxiosRequestConfig) {
        return SystemAdministratorApiFp(this.configuration).mgtAdministratorEnableAdministrator(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get administrator details
     * @param {SystemAdministratorApiMgtAdministratorGetAdministratorRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAdministratorGetAdministrator(requestParameters: SystemAdministratorApiMgtAdministratorGetAdministratorRequest, options?: RawAxiosRequestConfig) {
        return SystemAdministratorApiFp(this.configuration).mgtAdministratorGetAdministrator(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get administrator list
     * @param {SystemAdministratorApiMgtAdministratorGetAdministratorListRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAdministratorGetAdministratorList(requestParameters: SystemAdministratorApiMgtAdministratorGetAdministratorListRequest = {}, options?: RawAxiosRequestConfig) {
        return SystemAdministratorApiFp(this.configuration).mgtAdministratorGetAdministratorList(requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, requestParameters.username, requestParameters.phone, requestParameters.email, requestParameters.fullName, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Reset administrator password
     * @param {SystemAdministratorApiMgtAdministratorResetAdministratorPasswordRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAdministratorResetAdministratorPassword(requestParameters: SystemAdministratorApiMgtAdministratorResetAdministratorPasswordRequest, options?: RawAxiosRequestConfig) {
        return SystemAdministratorApiFp(this.configuration).mgtAdministratorResetAdministratorPassword(requestParameters.administratorResetPasswordParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Update Administrator
     * @param {SystemAdministratorApiMgtAdministratorUpdateAdministratorRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAdministratorUpdateAdministrator(requestParameters: SystemAdministratorApiMgtAdministratorUpdateAdministratorRequest, options?: RawAxiosRequestConfig) {
        return SystemAdministratorApiFp(this.configuration).mgtAdministratorUpdateAdministrator(requestParameters.administratorUpdateParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary List administrator roles
     * @param {SystemAdministratorApiMgtAdministratorGetRoleListRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAdministratorGetRoleList(requestParameters: SystemAdministratorApiMgtAdministratorGetRoleListRequest = {}, options?: RawAxiosRequestConfig) {
        return SystemAdministratorApiFp(this.configuration).mgtAdministratorGetRoleList(requestParameters.current, requestParameters.pageSize, requestParameters.name, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get administrator role
     * @param {SystemAdministratorApiMgtAdministratorGetRoleRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAdministratorGetRole(requestParameters: SystemAdministratorApiMgtAdministratorGetRoleRequest, options?: RawAxiosRequestConfig) {
        return SystemAdministratorApiFp(this.configuration).mgtAdministratorGetRole(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Create administrator role
     * @param {SystemAdministratorApiMgtAdministratorCreateRoleRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAdministratorCreateRole(requestParameters: SystemAdministratorApiMgtAdministratorCreateRoleRequest, options?: RawAxiosRequestConfig) {
        return SystemAdministratorApiFp(this.configuration).mgtAdministratorCreateRole(requestParameters.adminRoleCreateParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Update administrator role
     * @param {SystemAdministratorApiMgtAdministratorUpdateRoleRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAdministratorUpdateRole(requestParameters: SystemAdministratorApiMgtAdministratorUpdateRoleRequest, options?: RawAxiosRequestConfig) {
        return SystemAdministratorApiFp(this.configuration).mgtAdministratorUpdateRole(requestParameters.id, requestParameters.adminRoleUpdateParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Delete administrator role
     * @param {SystemAdministratorApiMgtAdministratorDeleteRoleRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAdministratorDeleteRole(requestParameters: SystemAdministratorApiMgtAdministratorDeleteRoleRequest, options?: RawAxiosRequestConfig) {
        return SystemAdministratorApiFp(this.configuration).mgtAdministratorDeleteRole(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Enable administrator role
     * @param {SystemAdministratorApiMgtAdministratorEnableRoleRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAdministratorEnableRole(requestParameters: SystemAdministratorApiMgtAdministratorEnableRoleRequest, options?: RawAxiosRequestConfig) {
        return SystemAdministratorApiFp(this.configuration).mgtAdministratorEnableRole(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Disable administrator role
     * @param {SystemAdministratorApiMgtAdministratorDisableRoleRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAdministratorDisableRole(requestParameters: SystemAdministratorApiMgtAdministratorDisableRoleRequest, options?: RawAxiosRequestConfig) {
        return SystemAdministratorApiFp(this.configuration).mgtAdministratorDisableRole(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary List administrator permissions
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAdministratorGetPermissionList(options?: RawAxiosRequestConfig) {
        return SystemAdministratorApiFp(this.configuration).mgtAdministratorGetPermissionList(options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get current administrator permissions
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAdministratorGetCurrentPermissions(options?: RawAxiosRequestConfig) {
        return SystemAdministratorApiFp(this.configuration).mgtAdministratorGetCurrentPermissions(options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Assign administrator roles
     * @param {SystemAdministratorApiMgtAdministratorAssignRolesRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtAdministratorAssignRoles(requestParameters: SystemAdministratorApiMgtAdministratorAssignRolesRequest, options?: RawAxiosRequestConfig) {
        return SystemAdministratorApiFp(this.configuration).mgtAdministratorAssignRoles(requestParameters.administratorAssignRolesParam, options).then((request) => request(this.axios, this.basePath));
    }
}

export const MgtAdministratorAdministratorParamCheckTypeEnum = {
    Email: 'EMAIL',
    Phone: 'PHONE',
    Name: 'NAME',
    Code: 'CODE',
    Username: 'USERNAME',
} as const;
export type MgtAdministratorAdministratorParamCheckTypeEnum = typeof MgtAdministratorAdministratorParamCheckTypeEnum[keyof typeof MgtAdministratorAdministratorParamCheckTypeEnum];
