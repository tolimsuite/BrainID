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
import type { ApiRestResultPageUserGroupListResult } from '../models';
// @ts-ignore
import type { ApiRestResultPageUserGroupMemberListResult } from '../models';
// @ts-ignore
import type { ApiRestResultUserGroupResult } from '../models';
// @ts-ignore
import type { Filter } from '../models';
// @ts-ignore
import type { Sort } from '../models';
// @ts-ignore
import type { UserGroupCreateParam } from '../models';
// @ts-ignore
import type { UserGroupUpdateParam } from '../models';
// @ts-ignore
import type { ApiRestResultUserGroupRefreshResult } from '../models';
// @ts-ignore
import type { ApiRestResultUserGroupRulePreviewResult } from '../models';
// @ts-ignore
import type { UserGroupRulePreviewParam } from '../models';
// @ts-ignore
import type { UserGroupRuleUpdateParam } from '../models';
// @ts-ignore
import type { ApiRestResultPageUserGroupRuleHistoryResult } from '../models';
// @ts-ignore
import type { UserGroupExceptionAddParam } from '../models';
// @ts-ignore
import type { UserGroupExceptionType } from '../models';
/**
 * UserGroupApi - axios parameter creator
 */
export const UserGroupApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary Add user group member
         * @param {string} id
         * @param {Array<string>} userIds Member ID
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGroupAddMember: async (id: string, userIds: Array<string>, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtUserGroupAddMember', 'id', id)
            // verify required parameter 'userIds' is not null or undefined
            assertParamExists('mgtUserGroupAddMember', 'userIds', userIds)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user_group/add_member/{id}`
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

            if (userIds) {
                localVarQueryParameter['userIds'] = userIds;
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
         * @summary Create user group
         * @param {UserGroupCreateParam} userGroupCreateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGroupCreateUserGroup: async (userGroupCreateParam: UserGroupCreateParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'userGroupCreateParam' is not null or undefined
            assertParamExists('mgtUserGroupCreateUserGroup', 'userGroupCreateParam', userGroupCreateParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user_group/create`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(userGroupCreateParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Delete user group
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGroupDeleteUserGroup: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtUserGroupDeleteUserGroup', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user_group/delete/{id}`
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
         * @summary Get user group details
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGroupGetUserGroup: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtUserGroupGetUserGroup', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user_group/get/{id}`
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
         * @summary Get user group list
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {string} [name] User group name
         * @param {string} [code] User group code
         * @param {string} [groupType] User group type
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGroupGetUserGroupList: async (current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, name?: string, code?: string, groupType?: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/user_group/list`;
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

            if (name !== undefined) {
                localVarQueryParameter['name'] = name;
            }

            if (code !== undefined) {
                localVarQueryParameter['code'] = code;
            }

            if (groupType !== undefined) {
                localVarQueryParameter['groupType'] = groupType;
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
         * @summary Get user group members
         * @param {string} id
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {string} [fullName] User name
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGroupGetUserGroupMemberList: async (id: string, current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, fullName?: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtUserGroupGetUserGroupMemberList', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user_group/{id}/member_list`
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
         * @summary Remove user group member
         * @param {string} id
         * @param {Array<string>} userIds User ID list
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGroupRemoveMember: async (id: string, userIds: Array<string>, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtUserGroupRemoveMember', 'id', id)
            // verify required parameter 'userIds' is not null or undefined
            assertParamExists('mgtUserGroupRemoveMember', 'userIds', userIds)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user_group/remove_member/{id}`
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

            if (userIds) {
                localVarQueryParameter['userIds'] = userIds;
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
         * @summary Update user group
         * @param {UserGroupUpdateParam} userGroupUpdateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGroupUpdateUserGroup: async (userGroupUpdateParam: UserGroupUpdateParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'userGroupUpdateParam' is not null or undefined
            assertParamExists('mgtUserGroupUpdateUserGroup', 'userGroupUpdateParam', userGroupUpdateParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user_group/update`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(userGroupUpdateParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Disable dynamic user group
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGroupDisable: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtUserGroupDisable', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user_group/disable/{id}`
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
         * @summary Enable dynamic user group
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGroupEnable: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtUserGroupEnable', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user_group/enable/{id}`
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
         * @summary Refresh dynamic user group
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGroupRefresh: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtUserGroupRefresh', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user_group/refresh/{id}`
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
         * @summary Preview dynamic user group filter rule
         * @param {UserGroupRulePreviewParam} userGroupRulePreviewParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGroupPreviewRule: async (userGroupRulePreviewParam: UserGroupRulePreviewParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'userGroupRulePreviewParam' is not null or undefined
            assertParamExists('mgtUserGroupPreviewRule', 'userGroupRulePreviewParam', userGroupRulePreviewParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user_group/preview_rule`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(userGroupRulePreviewParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },

        /**
         *
         * @summary Update dynamic user group filter rule
         * @param {UserGroupRuleUpdateParam} userGroupRuleUpdateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGroupUpdateRule: async (userGroupRuleUpdateParam: UserGroupRuleUpdateParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'userGroupRuleUpdateParam' is not null or undefined
            assertParamExists('mgtUserGroupUpdateRule', 'userGroupRuleUpdateParam', userGroupRuleUpdateParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user_group/update_rule`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(userGroupRuleUpdateParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },

        /**
         *
         * @summary Get user group rule history
         * @param {string} id
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGroupGetRuleHistory: async (id: string, current?: number, pageSize?: number, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtUserGroupGetRuleHistory', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user_group/rule_history/{id}`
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
         * @summary Get user group exception list
         * @param {string} id
         * @param {UserGroupExceptionType} exceptionType
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {string} [fullName] User name
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGroupGetExceptionList: async (id: string, exceptionType: UserGroupExceptionType, current?: number, pageSize?: number, fullName?: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtUserGroupGetExceptionList', 'id', id)
            // verify required parameter 'exceptionType' is not null or undefined
            assertParamExists('mgtUserGroupGetExceptionList', 'exceptionType', exceptionType)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user_group/exception_list/{id}`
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

            localVarQueryParameter['exceptionType'] = exceptionType;

            if (current !== undefined) {
                localVarQueryParameter['current'] = current;
            }

            if (pageSize !== undefined) {
                localVarQueryParameter['pageSize'] = pageSize;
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
         * @summary Add user group exceptions
         * @param {string} id
         * @param {UserGroupExceptionAddParam} userGroupExceptionAddParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGroupAddException: async (id: string, userGroupExceptionAddParam: UserGroupExceptionAddParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtUserGroupAddException', 'id', id)
            // verify required parameter 'userGroupExceptionAddParam' is not null or undefined
            assertParamExists('mgtUserGroupAddException', 'userGroupExceptionAddParam', userGroupExceptionAddParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user_group/exception/add/{id}`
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
            localVarRequestOptions.data = serializeDataIfNeeded(userGroupExceptionAddParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Remove user group exceptions
         * @param {string} id
         * @param {UserGroupExceptionType} exceptionType
         * @param {Array<string>} userIds User ID list
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGroupRemoveException: async (id: string, exceptionType: UserGroupExceptionType, userIds: Array<string>, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtUserGroupRemoveException', 'id', id)
            // verify required parameter 'exceptionType' is not null or undefined
            assertParamExists('mgtUserGroupRemoveException', 'exceptionType', exceptionType)
            // verify required parameter 'userIds' is not null or undefined
            assertParamExists('mgtUserGroupRemoveException', 'userIds', userIds)
            const localVarPath = `/apis/brainid.tolim.cn/v1/user_group/exception/remove/{id}`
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

            localVarQueryParameter['exceptionType'] = exceptionType;

            if (userIds) {
                localVarQueryParameter['userIds'] = userIds;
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
 * UserGroupApi - functional programming interface
 */
export const UserGroupApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = UserGroupApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary Add user group member
         * @param {string} id
         * @param {Array<string>} userIds Member ID
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserGroupAddMember(id: string, userIds: Array<string>, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserGroupAddMember(id, userIds, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserGroupApi.mgtUserGroupAddMember']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Create user group
         * @param {UserGroupCreateParam} userGroupCreateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserGroupCreateUserGroup(userGroupCreateParam: UserGroupCreateParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserGroupCreateUserGroup(userGroupCreateParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserGroupApi.mgtUserGroupCreateUserGroup']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Delete user group
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserGroupDeleteUserGroup(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserGroupDeleteUserGroup(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserGroupApi.mgtUserGroupDeleteUserGroup']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get user group details
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserGroupGetUserGroup(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultUserGroupResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserGroupGetUserGroup(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserGroupApi.mgtUserGroupGetUserGroup']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get user group list
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {string} [name] User group name
         * @param {string} [code] User group code
         * @param {string} [groupType] User group type
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserGroupGetUserGroupList(current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, name?: string, code?: string, groupType?: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultPageUserGroupListResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserGroupGetUserGroupList(current, pageSize, sorts, filters, name, code, groupType, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserGroupApi.mgtUserGroupGetUserGroupList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get user group members
         * @param {string} id
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {string} [fullName] User name
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserGroupGetUserGroupMemberList(id: string, current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, fullName?: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultPageUserGroupMemberListResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserGroupGetUserGroupMemberList(id, current, pageSize, sorts, filters, fullName, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserGroupApi.mgtUserGroupGetUserGroupMemberList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Remove user group member
         * @param {string} id
         * @param {Array<string>} userIds User ID list
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserGroupRemoveMember(id: string, userIds: Array<string>, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserGroupRemoveMember(id, userIds, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserGroupApi.mgtUserGroupRemoveMember']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Update user group
         * @param {UserGroupUpdateParam} userGroupUpdateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserGroupUpdateUserGroup(userGroupUpdateParam: UserGroupUpdateParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserGroupUpdateUserGroup(userGroupUpdateParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserGroupApi.mgtUserGroupUpdateUserGroup']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Disable dynamic user group
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserGroupDisable(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserGroupDisable(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserGroupApi.mgtUserGroupDisable']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },

        /**
         *
         * @summary Enable dynamic user group
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserGroupEnable(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserGroupEnable(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserGroupApi.mgtUserGroupEnable']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },

        /**
         *
         * @summary Refresh dynamic user group
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserGroupRefresh(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultUserGroupRefreshResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserGroupRefresh(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserGroupApi.mgtUserGroupRefresh']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },

        /**
         *
         * @summary Preview dynamic user group filter rule
         * @param {UserGroupRulePreviewParam} userGroupRulePreviewParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserGroupPreviewRule(userGroupRulePreviewParam: UserGroupRulePreviewParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultUserGroupRulePreviewResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserGroupPreviewRule(userGroupRulePreviewParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserGroupApi.mgtUserGroupPreviewRule']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },

        /**
         *
         * @summary Update dynamic user group filter rule
         * @param {UserGroupRuleUpdateParam} userGroupRuleUpdateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserGroupUpdateRule(userGroupRuleUpdateParam: UserGroupRuleUpdateParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultUserGroupRefreshResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserGroupUpdateRule(userGroupRuleUpdateParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserGroupApi.mgtUserGroupUpdateRule']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },

        /**
         *
         * @summary Get user group rule history
         * @param {string} id
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserGroupGetRuleHistory(id: string, current?: number, pageSize?: number, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultPageUserGroupRuleHistoryResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserGroupGetRuleHistory(id, current, pageSize, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserGroupApi.mgtUserGroupGetRuleHistory']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get user group exception list
         * @param {string} id
         * @param {UserGroupExceptionType} exceptionType
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {string} [fullName] User name
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserGroupGetExceptionList(id: string, exceptionType: UserGroupExceptionType, current?: number, pageSize?: number, fullName?: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultPageUserGroupMemberListResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserGroupGetExceptionList(id, exceptionType, current, pageSize, fullName, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserGroupApi.mgtUserGroupGetExceptionList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Add user group exceptions
         * @param {string} id
         * @param {UserGroupExceptionAddParam} userGroupExceptionAddParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserGroupAddException(id: string, userGroupExceptionAddParam: UserGroupExceptionAddParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserGroupAddException(id, userGroupExceptionAddParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserGroupApi.mgtUserGroupAddException']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Remove user group exceptions
         * @param {string} id
         * @param {UserGroupExceptionType} exceptionType
         * @param {Array<string>} userIds User ID list
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtUserGroupRemoveException(id: string, exceptionType: UserGroupExceptionType, userIds: Array<string>, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtUserGroupRemoveException(id, exceptionType, userIds, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['UserGroupApi.mgtUserGroupRemoveException']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * UserGroupApi - factory interface
 */
export const UserGroupApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = UserGroupApiFp(configuration)
    return {
        /**
         *
         * @summary Add user group member
         * @param {UserGroupApiMgtUserGroupAddMemberRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGroupAddMember(requestParameters: UserGroupApiMgtUserGroupAddMemberRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtUserGroupAddMember(requestParameters.id, requestParameters.userIds, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Create user group
         * @param {UserGroupApiMgtUserGroupCreateUserGroupRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGroupCreateUserGroup(requestParameters: UserGroupApiMgtUserGroupCreateUserGroupRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtUserGroupCreateUserGroup(requestParameters.userGroupCreateParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Delete user group
         * @param {UserGroupApiMgtUserGroupDeleteUserGroupRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGroupDeleteUserGroup(requestParameters: UserGroupApiMgtUserGroupDeleteUserGroupRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtUserGroupDeleteUserGroup(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get user group details
         * @param {UserGroupApiMgtUserGroupGetUserGroupRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGroupGetUserGroup(requestParameters: UserGroupApiMgtUserGroupGetUserGroupRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultUserGroupResult> {
            return localVarFp.mgtUserGroupGetUserGroup(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get user group list
         * @param {UserGroupApiMgtUserGroupGetUserGroupListRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGroupGetUserGroupList(requestParameters: UserGroupApiMgtUserGroupGetUserGroupListRequest = {}, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultPageUserGroupListResult> {
            return localVarFp.mgtUserGroupGetUserGroupList(requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, requestParameters.name, requestParameters.code, requestParameters.groupType, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get user group members
         * @param {UserGroupApiMgtUserGroupGetUserGroupMemberListRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGroupGetUserGroupMemberList(requestParameters: UserGroupApiMgtUserGroupGetUserGroupMemberListRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultPageUserGroupMemberListResult> {
            return localVarFp.mgtUserGroupGetUserGroupMemberList(requestParameters.id, requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, requestParameters.fullName, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Remove user group member
         * @param {UserGroupApiMgtUserGroupRemoveMemberRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGroupRemoveMember(requestParameters: UserGroupApiMgtUserGroupRemoveMemberRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtUserGroupRemoveMember(requestParameters.id, requestParameters.userIds, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Update user group
         * @param {UserGroupApiMgtUserGroupUpdateUserGroupRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGroupUpdateUserGroup(requestParameters: UserGroupApiMgtUserGroupUpdateUserGroupRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtUserGroupUpdateUserGroup(requestParameters.userGroupUpdateParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Disable dynamic user group
         * @param {UserGroupApiMgtUserGroupDisableRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGroupDisable(requestParameters: UserGroupApiMgtUserGroupDisableRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtUserGroupDisable(requestParameters.id, options).then((request) => request(axios, basePath));
        },

        /**
         *
         * @summary Enable dynamic user group
         * @param {UserGroupApiMgtUserGroupEnableRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGroupEnable(requestParameters: UserGroupApiMgtUserGroupEnableRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtUserGroupEnable(requestParameters.id, options).then((request) => request(axios, basePath));
        },

        /**
         *
         * @summary Refresh dynamic user group
         * @param {UserGroupApiMgtUserGroupRefreshRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGroupRefresh(requestParameters: UserGroupApiMgtUserGroupRefreshRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultUserGroupRefreshResult> {
            return localVarFp.mgtUserGroupRefresh(requestParameters.id, options).then((request) => request(axios, basePath));
        },

        /**
         *
         * @summary Preview dynamic user group filter rule
         * @param {UserGroupApiMgtUserGroupPreviewRuleRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGroupPreviewRule(requestParameters: UserGroupApiMgtUserGroupPreviewRuleRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultUserGroupRulePreviewResult> {
            return localVarFp.mgtUserGroupPreviewRule(requestParameters.userGroupRulePreviewParam, options).then((request) => request(axios, basePath));
        },

        /**
         *
         * @summary Update dynamic user group filter rule
         * @param {UserGroupApiMgtUserGroupUpdateRuleRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGroupUpdateRule(requestParameters: UserGroupApiMgtUserGroupUpdateRuleRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultUserGroupRefreshResult> {
            return localVarFp.mgtUserGroupUpdateRule(requestParameters.userGroupRuleUpdateParam, options).then((request) => request(axios, basePath));
        },

        /**
         *
         * @summary Get user group rule history
         * @param {UserGroupApiMgtUserGroupGetRuleHistoryRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGroupGetRuleHistory(requestParameters: UserGroupApiMgtUserGroupGetRuleHistoryRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultPageUserGroupRuleHistoryResult> {
            return localVarFp.mgtUserGroupGetRuleHistory(requestParameters.id, requestParameters.current, requestParameters.pageSize, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get user group exception list
         * @param {UserGroupApiMgtUserGroupGetExceptionListRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGroupGetExceptionList(requestParameters: UserGroupApiMgtUserGroupGetExceptionListRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultPageUserGroupMemberListResult> {
            return localVarFp.mgtUserGroupGetExceptionList(requestParameters.id, requestParameters.exceptionType, requestParameters.current, requestParameters.pageSize, requestParameters.fullName, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Add user group exceptions
         * @param {UserGroupApiMgtUserGroupAddExceptionRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGroupAddException(requestParameters: UserGroupApiMgtUserGroupAddExceptionRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtUserGroupAddException(requestParameters.id, requestParameters.userGroupExceptionAddParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Remove user group exceptions
         * @param {UserGroupApiMgtUserGroupRemoveExceptionRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtUserGroupRemoveException(requestParameters: UserGroupApiMgtUserGroupRemoveExceptionRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtUserGroupRemoveException(requestParameters.id, requestParameters.exceptionType, requestParameters.userIds, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for mgtUserGroupAddMember operation in UserGroupApi.
 */
export interface UserGroupApiMgtUserGroupAddMemberRequest {
    readonly id: string

    /**
     * Member ID
     */
    readonly userIds: Array<string>
}

/**
 * Request parameters for mgtUserGroupCreateUserGroup operation in UserGroupApi.
 */
export interface UserGroupApiMgtUserGroupCreateUserGroupRequest {
    readonly userGroupCreateParam: UserGroupCreateParam
}

/**
 * Request parameters for mgtUserGroupDeleteUserGroup operation in UserGroupApi.
 */
export interface UserGroupApiMgtUserGroupDeleteUserGroupRequest {
    readonly id: string
}

/**
 * Request parameters for mgtUserGroupGetUserGroup operation in UserGroupApi.
 */
export interface UserGroupApiMgtUserGroupGetUserGroupRequest {
    readonly id: string
}

/**
 * Request parameters for mgtUserGroupGetUserGroupList operation in UserGroupApi.
 */
export interface UserGroupApiMgtUserGroupGetUserGroupListRequest {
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
     * User group name
     */
    readonly name?: string

    /**
     * User group code
     */
    readonly code?: string

    /**
     * User group type
     */
    readonly groupType?: string
}

/**
 * Request parameters for mgtUserGroupGetUserGroupMemberList operation in UserGroupApi.
 */
export interface UserGroupApiMgtUserGroupGetUserGroupMemberListRequest {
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
     * User name
     */
    readonly fullName?: string
}

/**
 * Request parameters for mgtUserGroupRemoveMember operation in UserGroupApi.
 */
export interface UserGroupApiMgtUserGroupRemoveMemberRequest {
    readonly id: string

    /**
     * User ID list
     */
    readonly userIds: Array<string>
}

/**
 * Request parameters for mgtUserGroupUpdateUserGroup operation in UserGroupApi.
 */
export interface UserGroupApiMgtUserGroupUpdateUserGroupRequest {
    readonly userGroupUpdateParam: UserGroupUpdateParam
}

/**
 * Request parameters for mgtUserGroupDisable operation in UserGroupApi.
 */
export interface UserGroupApiMgtUserGroupDisableRequest {
    readonly id: string
}

/**
 * Request parameters for mgtUserGroupEnable operation in UserGroupApi.
 */
export interface UserGroupApiMgtUserGroupEnableRequest {
    readonly id: string
}

/**
 * Request parameters for mgtUserGroupRefresh operation in UserGroupApi.
 */
export interface UserGroupApiMgtUserGroupRefreshRequest {
    readonly id: string
}

/**
 * Request parameters for mgtUserGroupPreviewRule operation in UserGroupApi.
 */
export interface UserGroupApiMgtUserGroupPreviewRuleRequest {
    readonly userGroupRulePreviewParam: UserGroupRulePreviewParam
}

/**
 * Request parameters for mgtUserGroupUpdateRule operation in UserGroupApi.
 */
export interface UserGroupApiMgtUserGroupUpdateRuleRequest {
    readonly userGroupRuleUpdateParam: UserGroupRuleUpdateParam
}

/**
 * Request parameters for mgtUserGroupGetRuleHistory operation in UserGroupApi.
 */
export interface UserGroupApiMgtUserGroupGetRuleHistoryRequest {
    readonly id: string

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
 * Request parameters for mgtUserGroupGetExceptionList operation in UserGroupApi.
 */
export interface UserGroupApiMgtUserGroupGetExceptionListRequest {
    readonly id: string

    readonly exceptionType: UserGroupExceptionType

    /**
     * Current page, defaults to the first page
     */
    readonly current?: number

    /**
     * Page size, defaults to ten
     */
    readonly pageSize?: number

    /**
     * User name
     */
    readonly fullName?: string
}

/**
 * Request parameters for mgtUserGroupAddException operation in UserGroupApi.
 */
export interface UserGroupApiMgtUserGroupAddExceptionRequest {
    readonly id: string

    readonly userGroupExceptionAddParam: UserGroupExceptionAddParam
}

/**
 * Request parameters for mgtUserGroupRemoveException operation in UserGroupApi.
 */
export interface UserGroupApiMgtUserGroupRemoveExceptionRequest {
    readonly id: string

    readonly exceptionType: UserGroupExceptionType

    /**
     * User ID list
     */
    readonly userIds: Array<string>
}

/**
 * UserGroupApi - object-oriented interface
 */
export class UserGroupApi extends BaseAPI {
    /**
     *
     * @summary Add user group member
     * @param {UserGroupApiMgtUserGroupAddMemberRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserGroupAddMember(requestParameters: UserGroupApiMgtUserGroupAddMemberRequest, options?: RawAxiosRequestConfig) {
        return UserGroupApiFp(this.configuration).mgtUserGroupAddMember(requestParameters.id, requestParameters.userIds, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Create user group
     * @param {UserGroupApiMgtUserGroupCreateUserGroupRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserGroupCreateUserGroup(requestParameters: UserGroupApiMgtUserGroupCreateUserGroupRequest, options?: RawAxiosRequestConfig) {
        return UserGroupApiFp(this.configuration).mgtUserGroupCreateUserGroup(requestParameters.userGroupCreateParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Delete user group
     * @param {UserGroupApiMgtUserGroupDeleteUserGroupRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserGroupDeleteUserGroup(requestParameters: UserGroupApiMgtUserGroupDeleteUserGroupRequest, options?: RawAxiosRequestConfig) {
        return UserGroupApiFp(this.configuration).mgtUserGroupDeleteUserGroup(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get user group details
     * @param {UserGroupApiMgtUserGroupGetUserGroupRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserGroupGetUserGroup(requestParameters: UserGroupApiMgtUserGroupGetUserGroupRequest, options?: RawAxiosRequestConfig) {
        return UserGroupApiFp(this.configuration).mgtUserGroupGetUserGroup(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get user group list
     * @param {UserGroupApiMgtUserGroupGetUserGroupListRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserGroupGetUserGroupList(requestParameters: UserGroupApiMgtUserGroupGetUserGroupListRequest = {}, options?: RawAxiosRequestConfig) {
        return UserGroupApiFp(this.configuration).mgtUserGroupGetUserGroupList(requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, requestParameters.name, requestParameters.code, requestParameters.groupType, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get user group members
     * @param {UserGroupApiMgtUserGroupGetUserGroupMemberListRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserGroupGetUserGroupMemberList(requestParameters: UserGroupApiMgtUserGroupGetUserGroupMemberListRequest, options?: RawAxiosRequestConfig) {
        return UserGroupApiFp(this.configuration).mgtUserGroupGetUserGroupMemberList(requestParameters.id, requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, requestParameters.fullName, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Remove user group member
     * @param {UserGroupApiMgtUserGroupRemoveMemberRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserGroupRemoveMember(requestParameters: UserGroupApiMgtUserGroupRemoveMemberRequest, options?: RawAxiosRequestConfig) {
        return UserGroupApiFp(this.configuration).mgtUserGroupRemoveMember(requestParameters.id, requestParameters.userIds, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Update user group
     * @param {UserGroupApiMgtUserGroupUpdateUserGroupRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserGroupUpdateUserGroup(requestParameters: UserGroupApiMgtUserGroupUpdateUserGroupRequest, options?: RawAxiosRequestConfig) {
        return UserGroupApiFp(this.configuration).mgtUserGroupUpdateUserGroup(requestParameters.userGroupUpdateParam, options).then((request) => request(this.axios, this.basePath));
    }
    /**
     *
     * @summary Disable dynamic user group
     * @param {UserGroupApiMgtUserGroupDisableRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserGroupDisable(requestParameters: UserGroupApiMgtUserGroupDisableRequest, options?: RawAxiosRequestConfig) {
        return UserGroupApiFp(this.configuration).mgtUserGroupDisable(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Enable dynamic user group
     * @param {UserGroupApiMgtUserGroupEnableRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserGroupEnable(requestParameters: UserGroupApiMgtUserGroupEnableRequest, options?: RawAxiosRequestConfig) {
        return UserGroupApiFp(this.configuration).mgtUserGroupEnable(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Refresh dynamic user group
     * @param {UserGroupApiMgtUserGroupRefreshRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserGroupRefresh(requestParameters: UserGroupApiMgtUserGroupRefreshRequest, options?: RawAxiosRequestConfig) {
        return UserGroupApiFp(this.configuration).mgtUserGroupRefresh(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Preview dynamic user group filter rule
     * @param {UserGroupApiMgtUserGroupPreviewRuleRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserGroupPreviewRule(requestParameters: UserGroupApiMgtUserGroupPreviewRuleRequest, options?: RawAxiosRequestConfig) {
        return UserGroupApiFp(this.configuration).mgtUserGroupPreviewRule(requestParameters.userGroupRulePreviewParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Update dynamic user group filter rule
     * @param {UserGroupApiMgtUserGroupUpdateRuleRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserGroupUpdateRule(requestParameters: UserGroupApiMgtUserGroupUpdateRuleRequest, options?: RawAxiosRequestConfig) {
        return UserGroupApiFp(this.configuration).mgtUserGroupUpdateRule(requestParameters.userGroupRuleUpdateParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get user group rule history
     * @param {UserGroupApiMgtUserGroupGetRuleHistoryRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserGroupGetRuleHistory(requestParameters: UserGroupApiMgtUserGroupGetRuleHistoryRequest, options?: RawAxiosRequestConfig) {
        return UserGroupApiFp(this.configuration).mgtUserGroupGetRuleHistory(requestParameters.id, requestParameters.current, requestParameters.pageSize, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get user group exception list
     * @param {UserGroupApiMgtUserGroupGetExceptionListRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserGroupGetExceptionList(requestParameters: UserGroupApiMgtUserGroupGetExceptionListRequest, options?: RawAxiosRequestConfig) {
        return UserGroupApiFp(this.configuration).mgtUserGroupGetExceptionList(requestParameters.id, requestParameters.exceptionType, requestParameters.current, requestParameters.pageSize, requestParameters.fullName, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Add user group exceptions
     * @param {UserGroupApiMgtUserGroupAddExceptionRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserGroupAddException(requestParameters: UserGroupApiMgtUserGroupAddExceptionRequest, options?: RawAxiosRequestConfig) {
        return UserGroupApiFp(this.configuration).mgtUserGroupAddException(requestParameters.id, requestParameters.userGroupExceptionAddParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Remove user group exceptions
     * @param {UserGroupApiMgtUserGroupRemoveExceptionRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtUserGroupRemoveException(requestParameters: UserGroupApiMgtUserGroupRemoveExceptionRequest, options?: RawAxiosRequestConfig) {
        return UserGroupApiFp(this.configuration).mgtUserGroupRemoveException(requestParameters.id, requestParameters.exceptionType, requestParameters.userIds, options).then((request) => request(this.axios, this.basePath));
    }
}
