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
import type { ApiRestResultListBatchUserResult } from '../models';
// @ts-ignore
import type { ApiRestResultListUserIdpBindListResult } from '../models';
// @ts-ignore
import type { ApiRestResultPageUserListResult } from '../models';
// @ts-ignore
import type { ApiRestResultPageUserLoginAuditListResult } from '../models';
// @ts-ignore
import type { ApiRestResultUserResult } from '../models';
// @ts-ignore
import type { Filter } from '../models';
// @ts-ignore
import type { OpenApiResponsePageUserListResult } from '../models';
// @ts-ignore
import type { OpenApiResponseString } from '../models';
// @ts-ignore
import type { OpenApiResponseUserResult } from '../models';
// @ts-ignore
import type { OpenApiResponseVoid } from '../models';
// @ts-ignore
import type { OpenapiUserCreateParam } from '../models';
// @ts-ignore
import type { OpenapiUserUpdateParam } from '../models';
// @ts-ignore
import type { ResetPasswordParam } from '../models';
// @ts-ignore
import type { SendOptRequest } from '../models';
// @ts-ignore
import type { Sort } from '../models';
// @ts-ignore
import type { UserCreateParam } from '../models';
// @ts-ignore
import type { UserMergeParam } from '../models';
// @ts-ignore
import type { UserUpdateParam } from '../models';
/**
 * UserManagementApi - axios parameter creator
 */
export const UserManagementApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary Batch delete User
         * @param {Array<string>} ids
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserBatchDeleteUser: async (ids: Array<string>, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'ids' is not null or undefined
            assertParamExists('mgtUserBatchDeleteUser', 'ids', ids)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user/batch_delete`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'DELETE', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            if (ids) {
                localVarQueryParameter['ids'] = ids;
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
         * @summary Batch get user details
         * @param {Array<string>} ids
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserBatchGetUser: async (ids: Array<string>, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'ids' is not null or undefined
            assertParamExists('mgtUserBatchGetUser', 'ids', ids)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user/batch_get`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            if (ids) {
                localVarQueryParameter['ids'] = ids;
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
         * @summary Create User
         * @param {UserCreateParam} userCreateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserCreateUser: async (userCreateParam: UserCreateParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'userCreateParam' is not null or undefined
            assertParamExists('mgtUserCreateUser', 'userCreateParam', userCreateParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user/create`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(userCreateParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Delete User
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserDeleteUser: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtUserDeleteUser', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user/delete/{id}`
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
         * @summary Disable User
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserDisableUser: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtUserDisableUser', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user/disable/{id}`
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
         * @summary Enable User
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserEnableUser: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtUserEnableUser', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user/enable/{id}`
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
         * @summary Get user details
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGetUser: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtUserGetUser', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user/get/{id}`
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
         * @summary Query user identity provider bindings
         * @param {string} userId ID
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGetUserIdpBindList: async (userId: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'userId' is not null or undefined
            assertParamExists('mgtUserGetUserIdpBindList', 'userId', userId)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user/idp_bind`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            if (userId !== undefined) {
                localVarQueryParameter['userId'] = userId;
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
         * @summary Get user list
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {string} [username] Username
         * @param {string} [fullName] Full name
         * @param {string} [keyword] Username, full name, email or phone keyword
         * @param {string} [email] Email
         * @param {string} [phone] Phone number
         * @param {string} [organizationId] Organization ID
         * @param {boolean} [inclSubOrganization] Include child organizations
         * @param {MgtUserGetUserListStatusEnum} [status] Status
         * @param {string} [dataOrigin] Data origin
         * @param {boolean} [includeAdministrator] Include administrator accounts
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGetUserList: async (current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, username?: string, fullName?: string, keyword?: string, email?: string, phone?: string, organizationId?: string, inclSubOrganization?: boolean, status?: MgtUserGetUserListStatusEnum, dataOrigin?: string, includeAdministrator?: boolean, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/user/list`;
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

            if (fullName !== undefined) {
                localVarQueryParameter['fullName'] = fullName;
            }

            if (keyword !== undefined) {
                localVarQueryParameter['keyword'] = keyword;
            }

            if (email !== undefined) {
                localVarQueryParameter['email'] = email;
            }

            if (phone !== undefined) {
                localVarQueryParameter['phone'] = phone;
            }

            if (organizationId !== undefined) {
                localVarQueryParameter['organizationId'] = organizationId;
            }

            if (inclSubOrganization !== undefined) {
                localVarQueryParameter['inclSubOrganization'] = inclSubOrganization;
            }

            if (status !== undefined) {
                localVarQueryParameter['status'] = status;
            }

            if (dataOrigin !== undefined) {
                localVarQueryParameter['dataOrigin'] = dataOrigin;
            }

            if (includeAdministrator !== undefined) {
                localVarQueryParameter['includeAdministrator'] = includeAdministrator;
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
         * @summary Get users not in the specified user group
         * @param {string} id Group ID
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {string} [keyword] Keyword
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGetUserListNotInGroup: async (id: string, current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, keyword?: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtUserGetUserListNotInGroup', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user/notin_group_list`;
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

            if (id !== undefined) {
                localVarQueryParameter['id'] = id;
            }

            if (keyword !== undefined) {
                localVarQueryParameter['keyword'] = keyword;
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
         * Query user login audit list
         * @param {string} userId ID
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGetUserLoginAuditList: async (userId: string, current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'userId' is not null or undefined
            assertParamExists('mgtUserGetUserLoginAuditList', 'userId', userId)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user/login_audit/list`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            if (userId !== undefined) {
                localVarQueryParameter['userId'] = userId;
            }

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
         * @summary Merge User
         * @param {UserMergeParam} userMergeParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserMergeUser: async (userMergeParam: UserMergeParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'userMergeParam' is not null or undefined
            assertParamExists('mgtUserMergeUser', 'userMergeParam', userMergeParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user/merge`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(userMergeParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Reset user password
         * @param {ResetPasswordParam} resetPasswordParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserResetUserPassword: async (resetPasswordParam: ResetPasswordParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'resetPasswordParam' is not null or undefined
            assertParamExists('mgtUserResetUserPassword', 'resetPasswordParam', resetPasswordParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user/reset_password`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(resetPasswordParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @param {SendOptRequest} request
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserSend: async (request: SendOptRequest, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'request' is not null or undefined
            assertParamExists('mgtUserSend', 'request', request)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user/otp`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'POST', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            if (request !== undefined) {
                if (typeof request === 'object' && request !== null && !Array.isArray(request)) {
                    for (const [key, value] of Object.entries(request)) {
                        localVarQueryParameter[key] = value;
                    }
                } else {
                    localVarQueryParameter['request'] = request;
                }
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
         * @summary Delete user identity provider binding
         * @param {string} id ID
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserUnbindUserIdp: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtUserUnbindUserIdp', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user/unbind_idp`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'DELETE', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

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
         * @summary Unlock user
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserUnlockUser: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtUserUnlockUser', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user/unlock/{id}`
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
         * @summary Update User
         * @param {UserUpdateParam} userUpdateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserUpdateUser: async (userUpdateParam: UserUpdateParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'userUpdateParam' is not null or undefined
            assertParamExists('mgtUserUpdateUser', 'userUpdateParam', userUpdateParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user/update`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(userUpdateParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Parameter validation
         * @param {MgtUserUserParamCheckTypeEnum} type Validation type
         * @param {string} value Value
         * @param {string} id ID
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserUserParamCheck: async (type: MgtUserUserParamCheckTypeEnum, value: string, id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'type' is not null or undefined
            assertParamExists('mgtUserUserParamCheck', 'type', type)
            // verify required parameter 'value' is not null or undefined
            assertParamExists('mgtUserUserParamCheck', 'value', value)
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtUserUserParamCheck', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user/param_check`;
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
         * @summary Create user
         * @param {OpenapiUserCreateParam} openapiUserCreateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiUserCreateUser: async (openapiUserCreateParam: OpenapiUserCreateParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'openapiUserCreateParam' is not null or undefined
            assertParamExists('openapiUserCreateUser', 'openapiUserCreateParam', openapiUserCreateParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/account/user/create`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'POST', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            // authentication accessToken required
            await setApiKeyToObject(localVarHeaderParameter, "x-brainid-access-token", configuration)

            localVarHeaderParameter['Content-Type'] = 'application/json';
            localVarHeaderParameter['Accept'] = 'application/json';

            setSearchParams(localVarUrlObj, localVarQueryParameter);
            let headersFromBaseOptions = baseOptions && baseOptions.headers ? baseOptions.headers : {};
            localVarRequestOptions.headers = {...localVarHeaderParameter, ...headersFromBaseOptions, ...options.headers};
            localVarRequestOptions.data = serializeDataIfNeeded(openapiUserCreateParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Delete user
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiUserDeleteUser: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('openapiUserDeleteUser', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/account/user/delete/{id}`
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

            // authentication accessToken required
            await setApiKeyToObject(localVarHeaderParameter, "x-brainid-access-token", configuration)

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
         * @summary Disable user
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiUserDisableUser: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('openapiUserDisableUser', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/account/user/disable/{id}`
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

            // authentication accessToken required
            await setApiKeyToObject(localVarHeaderParameter, "x-brainid-access-token", configuration)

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
         * @summary Enable user
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiUserEnableUser: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('openapiUserEnableUser', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/account/user/enable/{id}`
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

            // authentication accessToken required
            await setApiKeyToObject(localVarHeaderParameter, "x-brainid-access-token", configuration)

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
         * @summary Get user
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiUserGetUser: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('openapiUserGetUser', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/account/user/{id}`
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

            // authentication accessToken required
            await setApiKeyToObject(localVarHeaderParameter, "x-brainid-access-token", configuration)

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
         * Exactly one parameter is required
         * @summary Get user ID
         * @param {string} [externalId]
         * @param {string} [phoneNumber]
         * @param {string} [email]
         * @param {string} [username]
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiUserGetUserIdByParams: async (externalId?: string, phoneNumber?: string, email?: string, username?: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/account/user/user_id`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            // authentication accessToken required
            await setApiKeyToObject(localVarHeaderParameter, "x-brainid-access-token", configuration)

            if (externalId !== undefined) {
                localVarQueryParameter['externalId'] = externalId;
            }

            if (phoneNumber !== undefined) {
                localVarQueryParameter['phoneNumber'] = phoneNumber;
            }

            if (email !== undefined) {
                localVarQueryParameter['email'] = email;
            }

            if (username !== undefined) {
                localVarQueryParameter['username'] = username;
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
         * @summary Get user list
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {string} [username] Username
         * @param {string} [fullName] Full name
         * @param {string} [keyword] Username, full name, email or phone keyword
         * @param {string} [email] Email
         * @param {string} [phone] Phone number
         * @param {string} [organizationId] Organization ID
         * @param {boolean} [inclSubOrganization] Include child organizations
         * @param {OpenapiUserGetUserListStatusEnum} [status] Status
         * @param {string} [dataOrigin] Data origin
         * @param {boolean} [includeAdministrator] Include administrator accounts
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiUserGetUserList: async (current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, username?: string, fullName?: string, keyword?: string, email?: string, phone?: string, organizationId?: string, inclSubOrganization?: boolean, status?: OpenapiUserGetUserListStatusEnum, dataOrigin?: string, includeAdministrator?: boolean, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/account/user/list`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            // authentication accessToken required
            await setApiKeyToObject(localVarHeaderParameter, "x-brainid-access-token", configuration)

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

            if (fullName !== undefined) {
                localVarQueryParameter['fullName'] = fullName;
            }

            if (keyword !== undefined) {
                localVarQueryParameter['keyword'] = keyword;
            }

            if (email !== undefined) {
                localVarQueryParameter['email'] = email;
            }

            if (phone !== undefined) {
                localVarQueryParameter['phone'] = phone;
            }

            if (organizationId !== undefined) {
                localVarQueryParameter['organizationId'] = organizationId;
            }

            if (inclSubOrganization !== undefined) {
                localVarQueryParameter['inclSubOrganization'] = inclSubOrganization;
            }

            if (status !== undefined) {
                localVarQueryParameter['status'] = status;
            }

            if (dataOrigin !== undefined) {
                localVarQueryParameter['dataOrigin'] = dataOrigin;
            }

            if (includeAdministrator !== undefined) {
                localVarQueryParameter['includeAdministrator'] = includeAdministrator;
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
         * @summary Update user
         * @param {OpenapiUserUpdateParam} openapiUserUpdateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiUserUpdateUser: async (openapiUserUpdateParam: OpenapiUserUpdateParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'openapiUserUpdateParam' is not null or undefined
            assertParamExists('openapiUserUpdateUser', 'openapiUserUpdateParam', openapiUserUpdateParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/account/user/update`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'PUT', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            // authentication accessToken required
            await setApiKeyToObject(localVarHeaderParameter, "x-brainid-access-token", configuration)

            localVarHeaderParameter['Content-Type'] = 'application/json';
            localVarHeaderParameter['Accept'] = 'application/json';

            setSearchParams(localVarUrlObj, localVarQueryParameter);
            let headersFromBaseOptions = baseOptions && baseOptions.headers ? baseOptions.headers : {};
            localVarRequestOptions.headers = {...localVarHeaderParameter, ...headersFromBaseOptions, ...options.headers};
            localVarRequestOptions.data = serializeDataIfNeeded(openapiUserUpdateParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
    }
};

/**
 * UserManagementApi - functional programming interface
 */
export const UserManagementApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = UserManagementApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary Batch delete User
         * @param {Array<string>} ids
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserBatchDeleteUser(ids: Array<string>, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserBatchDeleteUser(ids, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserManagementApi.mgtUserBatchDeleteUser']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Batch get user details
         * @param {Array<string>} ids
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserBatchGetUser(ids: Array<string>, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultListBatchUserResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserBatchGetUser(ids, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserManagementApi.mgtUserBatchGetUser']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Create User
         * @param {UserCreateParam} userCreateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserCreateUser(userCreateParam: UserCreateParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserCreateUser(userCreateParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserManagementApi.mgtUserCreateUser']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Delete User
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserDeleteUser(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserDeleteUser(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserManagementApi.mgtUserDeleteUser']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Disable User
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserDisableUser(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserDisableUser(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserManagementApi.mgtUserDisableUser']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Enable User
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserEnableUser(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserEnableUser(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserManagementApi.mgtUserEnableUser']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get user details
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserGetUser(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultUserResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserGetUser(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserManagementApi.mgtUserGetUser']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Query user identity provider bindings
         * @param {string} userId ID
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserGetUserIdpBindList(userId: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultListUserIdpBindListResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserGetUserIdpBindList(userId, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserManagementApi.mgtUserGetUserIdpBindList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get user list
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {string} [username] Username
         * @param {string} [fullName] Full name
         * @param {string} [keyword] Username, full name, email or phone keyword
         * @param {string} [email] Email
         * @param {string} [phone] Phone number
         * @param {string} [organizationId] Organization ID
         * @param {boolean} [inclSubOrganization] Include child organizations
         * @param {MgtUserGetUserListStatusEnum} [status] Status
         * @param {string} [dataOrigin] Data origin
         * @param {boolean} [includeAdministrator] Include administrator accounts
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserGetUserList(current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, username?: string, fullName?: string, keyword?: string, email?: string, phone?: string, organizationId?: string, inclSubOrganization?: boolean, status?: MgtUserGetUserListStatusEnum, dataOrigin?: string, includeAdministrator?: boolean, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultPageUserListResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserGetUserList(current, pageSize, sorts, filters, username, fullName, keyword, email, phone, organizationId, inclSubOrganization, status, dataOrigin, includeAdministrator, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserManagementApi.mgtUserGetUserList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get users not in the specified user group
         * @param {string} id Group ID
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {string} [keyword] Keyword
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserGetUserListNotInGroup(id: string, current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, keyword?: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultPageUserListResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserGetUserListNotInGroup(id, current, pageSize, sorts, filters, keyword, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserManagementApi.mgtUserGetUserListNotInGroup']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         * Query user login audit list
         * @param {string} userId ID
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserGetUserLoginAuditList(userId: string, current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultPageUserLoginAuditListResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserGetUserLoginAuditList(userId, current, pageSize, sorts, filters, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserManagementApi.mgtUserGetUserLoginAuditList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Merge User
         * @param {UserMergeParam} userMergeParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserMergeUser(userMergeParam: UserMergeParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserMergeUser(userMergeParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserManagementApi.mgtUserMergeUser']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Reset user password
         * @param {ResetPasswordParam} resetPasswordParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserResetUserPassword(resetPasswordParam: ResetPasswordParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserResetUserPassword(resetPasswordParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserManagementApi.mgtUserResetUserPassword']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @param {SendOptRequest} request
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserSend(request: SendOptRequest, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserSend(request, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserManagementApi.mgtUserSend']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Delete user identity provider binding
         * @param {string} id ID
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserUnbindUserIdp(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserUnbindUserIdp(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserManagementApi.mgtUserUnbindUserIdp']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Unlock user
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserUnlockUser(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserUnlockUser(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserManagementApi.mgtUserUnlockUser']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Update User
         * @param {UserUpdateParam} userUpdateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserUpdateUser(userUpdateParam: UserUpdateParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserUpdateUser(userUpdateParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserManagementApi.mgtUserUpdateUser']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Parameter validation
         * @param {MgtUserUserParamCheckTypeEnum} type Validation type
         * @param {string} value Value
         * @param {string} id ID
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserUserParamCheck(type: MgtUserUserParamCheckTypeEnum, value: string, id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserUserParamCheck(type, value, id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserManagementApi.mgtUserUserParamCheck']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Create user
         * @param {OpenapiUserCreateParam} openapiUserCreateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async openapiUserCreateUser(openapiUserCreateParam: OpenapiUserCreateParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<OpenApiResponseVoid>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.openapiUserCreateUser(openapiUserCreateParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserManagementApi.openapiUserCreateUser']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Delete user
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async openapiUserDeleteUser(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<OpenApiResponseVoid>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.openapiUserDeleteUser(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserManagementApi.openapiUserDeleteUser']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Disable user
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async openapiUserDisableUser(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<OpenApiResponseVoid>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.openapiUserDisableUser(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserManagementApi.openapiUserDisableUser']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Enable user
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async openapiUserEnableUser(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<OpenApiResponseVoid>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.openapiUserEnableUser(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserManagementApi.openapiUserEnableUser']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get user
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async openapiUserGetUser(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<OpenApiResponseUserResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.openapiUserGetUser(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserManagementApi.openapiUserGetUser']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         * Exactly one parameter is required
         * @summary Get user ID
         * @param {string} [externalId]
         * @param {string} [phoneNumber]
         * @param {string} [email]
         * @param {string} [username]
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async openapiUserGetUserIdByParams(externalId?: string, phoneNumber?: string, email?: string, username?: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<OpenApiResponseString>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.openapiUserGetUserIdByParams(externalId, phoneNumber, email, username, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserManagementApi.openapiUserGetUserIdByParams']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get user list
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {string} [username] Username
         * @param {string} [fullName] Full name
         * @param {string} [keyword] Username, full name, email or phone keyword
         * @param {string} [email] Email
         * @param {string} [phone] Phone number
         * @param {string} [organizationId] Organization ID
         * @param {boolean} [inclSubOrganization] Include child organizations
         * @param {OpenapiUserGetUserListStatusEnum} [status] Status
         * @param {string} [dataOrigin] Data origin
         * @param {boolean} [includeAdministrator] Include administrator accounts
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async openapiUserGetUserList(current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, username?: string, fullName?: string, keyword?: string, email?: string, phone?: string, organizationId?: string, inclSubOrganization?: boolean, status?: OpenapiUserGetUserListStatusEnum, dataOrigin?: string, includeAdministrator?: boolean, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<OpenApiResponsePageUserListResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.openapiUserGetUserList(current, pageSize, sorts, filters, username, fullName, keyword, email, phone, organizationId, inclSubOrganization, status, dataOrigin, includeAdministrator, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserManagementApi.openapiUserGetUserList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Update user
         * @param {OpenapiUserUpdateParam} openapiUserUpdateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async openapiUserUpdateUser(openapiUserUpdateParam: OpenapiUserUpdateParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<OpenApiResponseVoid>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.openapiUserUpdateUser(openapiUserUpdateParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserManagementApi.openapiUserUpdateUser']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * UserManagementApi - factory interface
 */
export const UserManagementApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = UserManagementApiFp(configuration)
    return {
        /**
         *
         * @summary Batch delete User
         * @param {UserManagementApiMgtUserBatchDeleteUserRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserBatchDeleteUser(requestParameters: UserManagementApiMgtUserBatchDeleteUserRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtUserBatchDeleteUser(requestParameters.ids, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Batch get user details
         * @param {UserManagementApiMgtUserBatchGetUserRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserBatchGetUser(requestParameters: UserManagementApiMgtUserBatchGetUserRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultListBatchUserResult> {
            return localVarFp.mgtUserBatchGetUser(requestParameters.ids, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Create User
         * @param {UserManagementApiMgtUserCreateUserRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserCreateUser(requestParameters: UserManagementApiMgtUserCreateUserRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtUserCreateUser(requestParameters.userCreateParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Delete User
         * @param {UserManagementApiMgtUserDeleteUserRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserDeleteUser(requestParameters: UserManagementApiMgtUserDeleteUserRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtUserDeleteUser(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Disable User
         * @param {UserManagementApiMgtUserDisableUserRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserDisableUser(requestParameters: UserManagementApiMgtUserDisableUserRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtUserDisableUser(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Enable User
         * @param {UserManagementApiMgtUserEnableUserRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserEnableUser(requestParameters: UserManagementApiMgtUserEnableUserRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtUserEnableUser(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get user details
         * @param {UserManagementApiMgtUserGetUserRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGetUser(requestParameters: UserManagementApiMgtUserGetUserRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultUserResult> {
            return localVarFp.mgtUserGetUser(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Query user identity provider bindings
         * @param {UserManagementApiMgtUserGetUserIdpBindListRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGetUserIdpBindList(requestParameters: UserManagementApiMgtUserGetUserIdpBindListRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultListUserIdpBindListResult> {
            return localVarFp.mgtUserGetUserIdpBindList(requestParameters.userId, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get user list
         * @param {UserManagementApiMgtUserGetUserListRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGetUserList(requestParameters: UserManagementApiMgtUserGetUserListRequest = {}, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultPageUserListResult> {
            return localVarFp.mgtUserGetUserList(requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, requestParameters.username, requestParameters.fullName, requestParameters.keyword, requestParameters.email, requestParameters.phone, requestParameters.organizationId, requestParameters.inclSubOrganization, requestParameters.status, requestParameters.dataOrigin, requestParameters.includeAdministrator, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get users not in the specified user group
         * @param {UserManagementApiMgtUserGetUserListNotInGroupRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGetUserListNotInGroup(requestParameters: UserManagementApiMgtUserGetUserListNotInGroupRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultPageUserListResult> {
            return localVarFp.mgtUserGetUserListNotInGroup(requestParameters.id, requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, requestParameters.keyword, options).then((request) => request(axios, basePath));
        },
        /**
         * Query user login audit list
         * @param {UserManagementApiMgtUserGetUserLoginAuditListRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGetUserLoginAuditList(requestParameters: UserManagementApiMgtUserGetUserLoginAuditListRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultPageUserLoginAuditListResult> {
            return localVarFp.mgtUserGetUserLoginAuditList(requestParameters.userId, requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Merge User
         * @param {UserManagementApiMgtUserMergeUserRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserMergeUser(requestParameters: UserManagementApiMgtUserMergeUserRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtUserMergeUser(requestParameters.userMergeParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Reset user password
         * @param {UserManagementApiMgtUserResetUserPasswordRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserResetUserPassword(requestParameters: UserManagementApiMgtUserResetUserPasswordRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtUserResetUserPassword(requestParameters.resetPasswordParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @param {UserManagementApiMgtUserSendRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserSend(requestParameters: UserManagementApiMgtUserSendRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtUserSend(requestParameters.request, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Delete user identity provider binding
         * @param {UserManagementApiMgtUserUnbindUserIdpRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserUnbindUserIdp(requestParameters: UserManagementApiMgtUserUnbindUserIdpRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtUserUnbindUserIdp(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Unlock user
         * @param {UserManagementApiMgtUserUnlockUserRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserUnlockUser(requestParameters: UserManagementApiMgtUserUnlockUserRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtUserUnlockUser(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Update User
         * @param {UserManagementApiMgtUserUpdateUserRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserUpdateUser(requestParameters: UserManagementApiMgtUserUpdateUserRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtUserUpdateUser(requestParameters.userUpdateParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Parameter validation
         * @param {UserManagementApiMgtUserUserParamCheckRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserUserParamCheck(requestParameters: UserManagementApiMgtUserUserParamCheckRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtUserUserParamCheck(requestParameters.type, requestParameters.value, requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Create user
         * @param {UserManagementApiOpenapiUserCreateUserRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiUserCreateUser(requestParameters: UserManagementApiOpenapiUserCreateUserRequest, options?: RawAxiosRequestConfig): AxiosPromise<OpenApiResponseVoid> {
            return localVarFp.openapiUserCreateUser(requestParameters.openapiUserCreateParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Delete user
         * @param {UserManagementApiOpenapiUserDeleteUserRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiUserDeleteUser(requestParameters: UserManagementApiOpenapiUserDeleteUserRequest, options?: RawAxiosRequestConfig): AxiosPromise<OpenApiResponseVoid> {
            return localVarFp.openapiUserDeleteUser(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Disable user
         * @param {UserManagementApiOpenapiUserDisableUserRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiUserDisableUser(requestParameters: UserManagementApiOpenapiUserDisableUserRequest, options?: RawAxiosRequestConfig): AxiosPromise<OpenApiResponseVoid> {
            return localVarFp.openapiUserDisableUser(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Enable user
         * @param {UserManagementApiOpenapiUserEnableUserRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiUserEnableUser(requestParameters: UserManagementApiOpenapiUserEnableUserRequest, options?: RawAxiosRequestConfig): AxiosPromise<OpenApiResponseVoid> {
            return localVarFp.openapiUserEnableUser(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get user
         * @param {UserManagementApiOpenapiUserGetUserRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiUserGetUser(requestParameters: UserManagementApiOpenapiUserGetUserRequest, options?: RawAxiosRequestConfig): AxiosPromise<OpenApiResponseUserResult> {
            return localVarFp.openapiUserGetUser(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         * Exactly one parameter is required
         * @summary Get user ID
         * @param {UserManagementApiOpenapiUserGetUserIdByParamsRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiUserGetUserIdByParams(requestParameters: UserManagementApiOpenapiUserGetUserIdByParamsRequest = {}, options?: RawAxiosRequestConfig): AxiosPromise<OpenApiResponseString> {
            return localVarFp.openapiUserGetUserIdByParams(requestParameters.externalId, requestParameters.phoneNumber, requestParameters.email, requestParameters.username, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get user list
         * @param {UserManagementApiOpenapiUserGetUserListRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiUserGetUserList(requestParameters: UserManagementApiOpenapiUserGetUserListRequest = {}, options?: RawAxiosRequestConfig): AxiosPromise<OpenApiResponsePageUserListResult> {
            return localVarFp.openapiUserGetUserList(requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, requestParameters.username, requestParameters.fullName, requestParameters.keyword, requestParameters.email, requestParameters.phone, requestParameters.organizationId, requestParameters.inclSubOrganization, requestParameters.status, requestParameters.dataOrigin, requestParameters.includeAdministrator, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Update user
         * @param {UserManagementApiOpenapiUserUpdateUserRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiUserUpdateUser(requestParameters: UserManagementApiOpenapiUserUpdateUserRequest, options?: RawAxiosRequestConfig): AxiosPromise<OpenApiResponseVoid> {
            return localVarFp.openapiUserUpdateUser(requestParameters.openapiUserUpdateParam, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for mgtUserBatchDeleteUser operation in UserManagementApi.
 */
export interface UserManagementApiMgtUserBatchDeleteUserRequest {
    readonly ids: Array<string>
}

/**
 * Request parameters for mgtUserBatchGetUser operation in UserManagementApi.
 */
export interface UserManagementApiMgtUserBatchGetUserRequest {
    readonly ids: Array<string>
}

/**
 * Request parameters for mgtUserCreateUser operation in UserManagementApi.
 */
export interface UserManagementApiMgtUserCreateUserRequest {
    readonly userCreateParam: UserCreateParam
}

/**
 * Request parameters for mgtUserDeleteUser operation in UserManagementApi.
 */
export interface UserManagementApiMgtUserDeleteUserRequest {
    readonly id: string
}

/**
 * Request parameters for mgtUserDisableUser operation in UserManagementApi.
 */
export interface UserManagementApiMgtUserDisableUserRequest {
    readonly id: string
}

/**
 * Request parameters for mgtUserEnableUser operation in UserManagementApi.
 */
export interface UserManagementApiMgtUserEnableUserRequest {
    readonly id: string
}

/**
 * Request parameters for mgtUserGetUser operation in UserManagementApi.
 */
export interface UserManagementApiMgtUserGetUserRequest {
    readonly id: string
}

/**
 * Request parameters for mgtUserGetUserIdpBindList operation in UserManagementApi.
 */
export interface UserManagementApiMgtUserGetUserIdpBindListRequest {
    /**
     * ID
     */
    readonly userId: string
}

/**
 * Request parameters for mgtUserGetUserList operation in UserManagementApi.
 */
export interface UserManagementApiMgtUserGetUserListRequest {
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
     * Full name
     */
    readonly fullName?: string

    /**
     * Username, full name, email or phone keyword
     */
    readonly keyword?: string

    /**
     * Email
     */
    readonly email?: string

    /**
     * Phone number
     */
    readonly phone?: string

    /**
     * Organization ID
     */
    readonly organizationId?: string

    /**
     * Include child organizations
     */
    readonly inclSubOrganization?: boolean

    /**
     * Status
     */
    readonly status?: MgtUserGetUserListStatusEnum

    /**
     * Data origin
     */
    readonly dataOrigin?: string

    /**
     * Include administrator accounts
     */
    readonly includeAdministrator?: boolean
}

/**
 * Request parameters for mgtUserGetUserListNotInGroup operation in UserManagementApi.
 */
export interface UserManagementApiMgtUserGetUserListNotInGroupRequest {
    /**
     * Group ID
     */
    readonly id: string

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
     * Keyword
     */
    readonly keyword?: string
}

/**
 * Request parameters for mgtUserGetUserLoginAuditList operation in UserManagementApi.
 */
export interface UserManagementApiMgtUserGetUserLoginAuditListRequest {
    /**
     * ID
     */
    readonly userId: string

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
}

/**
 * Request parameters for mgtUserMergeUser operation in UserManagementApi.
 */
export interface UserManagementApiMgtUserMergeUserRequest {
    readonly userMergeParam: UserMergeParam
}

/**
 * Request parameters for mgtUserResetUserPassword operation in UserManagementApi.
 */
export interface UserManagementApiMgtUserResetUserPasswordRequest {
    readonly resetPasswordParam: ResetPasswordParam
}

/**
 * Request parameters for mgtUserSend operation in UserManagementApi.
 */
export interface UserManagementApiMgtUserSendRequest {
    readonly request: SendOptRequest
}

/**
 * Request parameters for mgtUserUnbindUserIdp operation in UserManagementApi.
 */
export interface UserManagementApiMgtUserUnbindUserIdpRequest {
    /**
     * ID
     */
    readonly id: string
}

/**
 * Request parameters for mgtUserUnlockUser operation in UserManagementApi.
 */
export interface UserManagementApiMgtUserUnlockUserRequest {
    readonly id: string
}

/**
 * Request parameters for mgtUserUpdateUser operation in UserManagementApi.
 */
export interface UserManagementApiMgtUserUpdateUserRequest {
    readonly userUpdateParam: UserUpdateParam
}

/**
 * Request parameters for mgtUserUserParamCheck operation in UserManagementApi.
 */
export interface UserManagementApiMgtUserUserParamCheckRequest {
    /**
     * Validation type
     */
    readonly type: MgtUserUserParamCheckTypeEnum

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
 * Request parameters for openapiUserCreateUser operation in UserManagementApi.
 */
export interface UserManagementApiOpenapiUserCreateUserRequest {
    readonly openapiUserCreateParam: OpenapiUserCreateParam
}

/**
 * Request parameters for openapiUserDeleteUser operation in UserManagementApi.
 */
export interface UserManagementApiOpenapiUserDeleteUserRequest {
    readonly id: string
}

/**
 * Request parameters for openapiUserDisableUser operation in UserManagementApi.
 */
export interface UserManagementApiOpenapiUserDisableUserRequest {
    readonly id: string
}

/**
 * Request parameters for openapiUserEnableUser operation in UserManagementApi.
 */
export interface UserManagementApiOpenapiUserEnableUserRequest {
    readonly id: string
}

/**
 * Request parameters for openapiUserGetUser operation in UserManagementApi.
 */
export interface UserManagementApiOpenapiUserGetUserRequest {
    readonly id: string
}

/**
 * Request parameters for openapiUserGetUserIdByParams operation in UserManagementApi.
 */
export interface UserManagementApiOpenapiUserGetUserIdByParamsRequest {
    readonly externalId?: string

    readonly phoneNumber?: string

    readonly email?: string

    readonly username?: string
}

/**
 * Request parameters for openapiUserGetUserList operation in UserManagementApi.
 */
export interface UserManagementApiOpenapiUserGetUserListRequest {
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
     * Full name
     */
    readonly fullName?: string

    /**
     * Username, full name, email or phone keyword
     */
    readonly keyword?: string

    /**
     * Email
     */
    readonly email?: string

    /**
     * Phone number
     */
    readonly phone?: string

    /**
     * Organization ID
     */
    readonly organizationId?: string

    /**
     * Include child organizations
     */
    readonly inclSubOrganization?: boolean

    /**
     * Status
     */
    readonly status?: OpenapiUserGetUserListStatusEnum

    /**
     * Data origin
     */
    readonly dataOrigin?: string

    /**
     * Include administrator accounts
     */
    readonly includeAdministrator?: boolean
}

/**
 * Request parameters for openapiUserUpdateUser operation in UserManagementApi.
 */
export interface UserManagementApiOpenapiUserUpdateUserRequest {
    readonly openapiUserUpdateParam: OpenapiUserUpdateParam
}

/**
 * UserManagementApi - object-oriented interface
 */
export class UserManagementApi extends BaseAPI {
    /**
     *
     * @summary Batch delete User
     * @param {UserManagementApiMgtUserBatchDeleteUserRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserBatchDeleteUser(requestParameters: UserManagementApiMgtUserBatchDeleteUserRequest, options?: RawAxiosRequestConfig) {
        return UserManagementApiFp(this.configuration).mgtUserBatchDeleteUser(requestParameters.ids, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Batch get user details
     * @param {UserManagementApiMgtUserBatchGetUserRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserBatchGetUser(requestParameters: UserManagementApiMgtUserBatchGetUserRequest, options?: RawAxiosRequestConfig) {
        return UserManagementApiFp(this.configuration).mgtUserBatchGetUser(requestParameters.ids, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Create User
     * @param {UserManagementApiMgtUserCreateUserRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserCreateUser(requestParameters: UserManagementApiMgtUserCreateUserRequest, options?: RawAxiosRequestConfig) {
        return UserManagementApiFp(this.configuration).mgtUserCreateUser(requestParameters.userCreateParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Delete User
     * @param {UserManagementApiMgtUserDeleteUserRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserDeleteUser(requestParameters: UserManagementApiMgtUserDeleteUserRequest, options?: RawAxiosRequestConfig) {
        return UserManagementApiFp(this.configuration).mgtUserDeleteUser(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Disable User
     * @param {UserManagementApiMgtUserDisableUserRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserDisableUser(requestParameters: UserManagementApiMgtUserDisableUserRequest, options?: RawAxiosRequestConfig) {
        return UserManagementApiFp(this.configuration).mgtUserDisableUser(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Enable User
     * @param {UserManagementApiMgtUserEnableUserRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserEnableUser(requestParameters: UserManagementApiMgtUserEnableUserRequest, options?: RawAxiosRequestConfig) {
        return UserManagementApiFp(this.configuration).mgtUserEnableUser(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get user details
     * @param {UserManagementApiMgtUserGetUserRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserGetUser(requestParameters: UserManagementApiMgtUserGetUserRequest, options?: RawAxiosRequestConfig) {
        return UserManagementApiFp(this.configuration).mgtUserGetUser(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Query user identity provider bindings
     * @param {UserManagementApiMgtUserGetUserIdpBindListRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserGetUserIdpBindList(requestParameters: UserManagementApiMgtUserGetUserIdpBindListRequest, options?: RawAxiosRequestConfig) {
        return UserManagementApiFp(this.configuration).mgtUserGetUserIdpBindList(requestParameters.userId, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get user list
     * @param {UserManagementApiMgtUserGetUserListRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserGetUserList(requestParameters: UserManagementApiMgtUserGetUserListRequest = {}, options?: RawAxiosRequestConfig) {
        return UserManagementApiFp(this.configuration).mgtUserGetUserList(requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, requestParameters.username, requestParameters.fullName, requestParameters.keyword, requestParameters.email, requestParameters.phone, requestParameters.organizationId, requestParameters.inclSubOrganization, requestParameters.status, requestParameters.dataOrigin, requestParameters.includeAdministrator, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get users not in the specified user group
     * @param {UserManagementApiMgtUserGetUserListNotInGroupRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserGetUserListNotInGroup(requestParameters: UserManagementApiMgtUserGetUserListNotInGroupRequest, options?: RawAxiosRequestConfig) {
        return UserManagementApiFp(this.configuration).mgtUserGetUserListNotInGroup(requestParameters.id, requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, requestParameters.keyword, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     * Query user login audit list
     * @param {UserManagementApiMgtUserGetUserLoginAuditListRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserGetUserLoginAuditList(requestParameters: UserManagementApiMgtUserGetUserLoginAuditListRequest, options?: RawAxiosRequestConfig) {
        return UserManagementApiFp(this.configuration).mgtUserGetUserLoginAuditList(requestParameters.userId, requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Merge User
     * @param {UserManagementApiMgtUserMergeUserRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserMergeUser(requestParameters: UserManagementApiMgtUserMergeUserRequest, options?: RawAxiosRequestConfig) {
        return UserManagementApiFp(this.configuration).mgtUserMergeUser(requestParameters.userMergeParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Reset user password
     * @param {UserManagementApiMgtUserResetUserPasswordRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserResetUserPassword(requestParameters: UserManagementApiMgtUserResetUserPasswordRequest, options?: RawAxiosRequestConfig) {
        return UserManagementApiFp(this.configuration).mgtUserResetUserPassword(requestParameters.resetPasswordParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @param {UserManagementApiMgtUserSendRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserSend(requestParameters: UserManagementApiMgtUserSendRequest, options?: RawAxiosRequestConfig) {
        return UserManagementApiFp(this.configuration).mgtUserSend(requestParameters.request, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Delete user identity provider binding
     * @param {UserManagementApiMgtUserUnbindUserIdpRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserUnbindUserIdp(requestParameters: UserManagementApiMgtUserUnbindUserIdpRequest, options?: RawAxiosRequestConfig) {
        return UserManagementApiFp(this.configuration).mgtUserUnbindUserIdp(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Unlock user
     * @param {UserManagementApiMgtUserUnlockUserRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserUnlockUser(requestParameters: UserManagementApiMgtUserUnlockUserRequest, options?: RawAxiosRequestConfig) {
        return UserManagementApiFp(this.configuration).mgtUserUnlockUser(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Update User
     * @param {UserManagementApiMgtUserUpdateUserRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserUpdateUser(requestParameters: UserManagementApiMgtUserUpdateUserRequest, options?: RawAxiosRequestConfig) {
        return UserManagementApiFp(this.configuration).mgtUserUpdateUser(requestParameters.userUpdateParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Parameter validation
     * @param {UserManagementApiMgtUserUserParamCheckRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserUserParamCheck(requestParameters: UserManagementApiMgtUserUserParamCheckRequest, options?: RawAxiosRequestConfig) {
        return UserManagementApiFp(this.configuration).mgtUserUserParamCheck(requestParameters.type, requestParameters.value, requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Create user
     * @param {UserManagementApiOpenapiUserCreateUserRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public openapiUserCreateUser(requestParameters: UserManagementApiOpenapiUserCreateUserRequest, options?: RawAxiosRequestConfig) {
        return UserManagementApiFp(this.configuration).openapiUserCreateUser(requestParameters.openapiUserCreateParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Delete user
     * @param {UserManagementApiOpenapiUserDeleteUserRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public openapiUserDeleteUser(requestParameters: UserManagementApiOpenapiUserDeleteUserRequest, options?: RawAxiosRequestConfig) {
        return UserManagementApiFp(this.configuration).openapiUserDeleteUser(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Disable user
     * @param {UserManagementApiOpenapiUserDisableUserRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public openapiUserDisableUser(requestParameters: UserManagementApiOpenapiUserDisableUserRequest, options?: RawAxiosRequestConfig) {
        return UserManagementApiFp(this.configuration).openapiUserDisableUser(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Enable user
     * @param {UserManagementApiOpenapiUserEnableUserRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public openapiUserEnableUser(requestParameters: UserManagementApiOpenapiUserEnableUserRequest, options?: RawAxiosRequestConfig) {
        return UserManagementApiFp(this.configuration).openapiUserEnableUser(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get user
     * @param {UserManagementApiOpenapiUserGetUserRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public openapiUserGetUser(requestParameters: UserManagementApiOpenapiUserGetUserRequest, options?: RawAxiosRequestConfig) {
        return UserManagementApiFp(this.configuration).openapiUserGetUser(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     * Exactly one parameter is required
     * @summary Get user ID
     * @param {UserManagementApiOpenapiUserGetUserIdByParamsRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public openapiUserGetUserIdByParams(requestParameters: UserManagementApiOpenapiUserGetUserIdByParamsRequest = {}, options?: RawAxiosRequestConfig) {
        return UserManagementApiFp(this.configuration).openapiUserGetUserIdByParams(requestParameters.externalId, requestParameters.phoneNumber, requestParameters.email, requestParameters.username, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get user list
     * @param {UserManagementApiOpenapiUserGetUserListRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public openapiUserGetUserList(requestParameters: UserManagementApiOpenapiUserGetUserListRequest = {}, options?: RawAxiosRequestConfig) {
        return UserManagementApiFp(this.configuration).openapiUserGetUserList(requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, requestParameters.username, requestParameters.fullName, requestParameters.keyword, requestParameters.email, requestParameters.phone, requestParameters.organizationId, requestParameters.inclSubOrganization, requestParameters.status, requestParameters.dataOrigin, requestParameters.includeAdministrator, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Update user
     * @param {UserManagementApiOpenapiUserUpdateUserRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public openapiUserUpdateUser(requestParameters: UserManagementApiOpenapiUserUpdateUserRequest, options?: RawAxiosRequestConfig) {
        return UserManagementApiFp(this.configuration).openapiUserUpdateUser(requestParameters.openapiUserUpdateParam, options).then((request) => request(this.axios, this.basePath));
    }
}

export const MgtUserGetUserListStatusEnum = {
    Enabled: 'enabled',
    Disabled: 'disabled',
    Locked: 'locked',
    ExpiredLocked: 'expired_locked',
    PasswordExpiredLocked: 'password_expired_locked',
} as const;
export type MgtUserGetUserListStatusEnum = typeof MgtUserGetUserListStatusEnum[keyof typeof MgtUserGetUserListStatusEnum];
export const MgtUserUserParamCheckTypeEnum = {
    Email: 'EMAIL',
    Phone: 'PHONE',
    Name: 'NAME',
    Code: 'CODE',
    Username: 'USERNAME',
} as const;
export type MgtUserUserParamCheckTypeEnum = typeof MgtUserUserParamCheckTypeEnum[keyof typeof MgtUserUserParamCheckTypeEnum];
export const OpenapiUserGetUserListStatusEnum = {
    Enabled: 'enabled',
    Disabled: 'disabled',
    Locked: 'locked',
    ExpiredLocked: 'expired_locked',
    PasswordExpiredLocked: 'password_expired_locked',
} as const;
export type OpenapiUserGetUserListStatusEnum = typeof OpenapiUserGetUserListStatusEnum[keyof typeof OpenapiUserGetUserListStatusEnum];
