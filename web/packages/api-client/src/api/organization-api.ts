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
import type { ApiRestResultListBatchOrganizationResult } from '../models';
// @ts-ignore
import type { ApiRestResultListOrganizationChildResult } from '../models';
// @ts-ignore
import type { ApiRestResultListSearchOrganizationResult } from '../models';
// @ts-ignore
import type { ApiRestResultListSearchOrganizationTreeResult } from '../models';
// @ts-ignore
import type { ApiRestResultOrganizationResult } from '../models';
// @ts-ignore
import type { ApiRestResultOrganizationRootResult } from '../models';
// @ts-ignore
import type { Filter } from '../models';
// @ts-ignore
import type { OpenApiResponseOrganizationResult } from '../models';
// @ts-ignore
import type { OpenApiResponsePageOrganizationChildResult } from '../models';
// @ts-ignore
import type { OpenApiResponseString } from '../models';
// @ts-ignore
import type { OpenApiResponseVoid } from '../models';
// @ts-ignore
import type { OpenapiOrganizationCreateParam } from '../models';
// @ts-ignore
import type { OpenapiOrganizationUpdateParam } from '../models';
// @ts-ignore
import type { OrganizationCreateParam } from '../models';
// @ts-ignore
import type { OrganizationUpdateParam } from '../models';
// @ts-ignore
import type { Sort } from '../models';
/**
 * OrganizationApi - axios parameter creator
 */
export const OrganizationApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         *
         * @summary Batch get organization details
         * @param {Array<string>} ids
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtOrganizationBatchGetOrganization: async (ids: Array<string>, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'ids' is not null or undefined
            assertParamExists('mgtOrganizationBatchGetOrganization', 'ids', ids)
            const localVarPath = `/apis/brainid.tolim.cn/v1/organization/batch_get`;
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
         * @summary Create organization
         * @param {OrganizationCreateParam} organizationCreateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtOrganizationCreateOrganization: async (organizationCreateParam: OrganizationCreateParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'organizationCreateParam' is not null or undefined
            assertParamExists('mgtOrganizationCreateOrganization', 'organizationCreateParam', organizationCreateParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/organization/create`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(organizationCreateParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Delete organization
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtOrganizationDeleteOrganization: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtOrganizationDeleteOrganization', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/organization/delete/{id}`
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
         * @summary Disable organization
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtOrganizationDisableOrganization: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtOrganizationDisableOrganization', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/organization/disable/{id}`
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
         * @summary Enable organization
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtOrganizationEnableOrganization: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtOrganizationEnableOrganization', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/organization/enable/{id}`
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
         * @summary Search organization tree
         * @param {string} keyWord
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtOrganizationFilterOrganizationTree: async (keyWord: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'keyWord' is not null or undefined
            assertParamExists('mgtOrganizationFilterOrganizationTree', 'keyWord', keyWord)
            const localVarPath = `/apis/brainid.tolim.cn/v1/organization/search/tree`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            if (keyWord !== undefined) {
                localVarQueryParameter['keyWord'] = keyWord;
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
         * @summary Get child organizations
         * @param {string} parentId
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtOrganizationGetChildOrganization: async (parentId: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'parentId' is not null or undefined
            assertParamExists('mgtOrganizationGetChildOrganization', 'parentId', parentId)
            const localVarPath = `/apis/brainid.tolim.cn/v1/organization/get_child`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            if (parentId !== undefined) {
                localVarQueryParameter['parentId'] = parentId;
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
         * @summary Get organization details
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtOrganizationGetOrganization: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtOrganizationGetOrganization', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/organization/get/{id}`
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
         * @summary Get root organization
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtOrganizationGetRootOrganization: async (options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            const localVarPath = `/apis/brainid.tolim.cn/v1/organization/get_root`;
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
         * @summary Move organization
         * @param {string} id
         * @param {string} parentId
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtOrganizationMoveOrganization: async (id: string, parentId: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('mgtOrganizationMoveOrganization', 'id', id)
            // verify required parameter 'parentId' is not null or undefined
            assertParamExists('mgtOrganizationMoveOrganization', 'parentId', parentId)
            const localVarPath = `/apis/brainid.tolim.cn/v1/organization/move`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'PUT', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            if (id !== undefined) {
                localVarQueryParameter['id'] = id;
            }

            if (parentId !== undefined) {
                localVarQueryParameter['parentId'] = parentId;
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
         * @summary Search organizations
         * @param {string} keyWord
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtOrganizationSearchOrganization: async (keyWord: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'keyWord' is not null or undefined
            assertParamExists('mgtOrganizationSearchOrganization', 'keyWord', keyWord)
            const localVarPath = `/apis/brainid.tolim.cn/v1/organization/search`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            if (keyWord !== undefined) {
                localVarQueryParameter['keyWord'] = keyWord;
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
         * @summary Update organization
         * @param {OrganizationUpdateParam} organizationUpdateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtOrganizationUpdateOrganization: async (organizationUpdateParam: OrganizationUpdateParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'organizationUpdateParam' is not null or undefined
            assertParamExists('mgtOrganizationUpdateOrganization', 'organizationUpdateParam', organizationUpdateParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/organization/update`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(organizationUpdateParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Create organization
         * @param {OpenapiOrganizationCreateParam} openapiOrganizationCreateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiOrganizationCreateOrganization: async (openapiOrganizationCreateParam: OpenapiOrganizationCreateParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'openapiOrganizationCreateParam' is not null or undefined
            assertParamExists('openapiOrganizationCreateOrganization', 'openapiOrganizationCreateParam', openapiOrganizationCreateParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/account/organization/create`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(openapiOrganizationCreateParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         *
         * @summary Delete organization
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiOrganizationDeleteOrganization: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('openapiOrganizationDeleteOrganization', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/account/organization/delete/{id}`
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
         * @summary Disable organization
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiOrganizationDisableOrganization: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('openapiOrganizationDisableOrganization', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/account/organization/disable/{id}`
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
         * @summary Enable organization
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiOrganizationEnableOrganization: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('openapiOrganizationEnableOrganization', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/account/organization/enable/{id}`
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
         * @summary Get child organizations by parent ID
         * @param {string} parentId
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiOrganizationGetChildOrganization: async (parentId: string, current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'parentId' is not null or undefined
            assertParamExists('openapiOrganizationGetChildOrganization', 'parentId', parentId)
            const localVarPath = `/apis/brainid.tolim.cn/v1/account/organization/{parentId}/lst`
                .replace('{parentId}', encodeURIComponent(String(parentId)));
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
         * @summary Get organization by ID
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiOrganizationGetOrganization: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'id' is not null or undefined
            assertParamExists('openapiOrganizationGetOrganization', 'id', id)
            const localVarPath = `/apis/brainid.tolim.cn/v1/account/organization/{id}`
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
         *
         * @summary Get organization ID by external ID
         * @param {string} externalId
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiOrganizationGetOrganizationIdByExternalId: async (externalId: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'externalId' is not null or undefined
            assertParamExists('openapiOrganizationGetOrganizationIdByExternalId', 'externalId', externalId)
            const localVarPath = `/apis/brainid.tolim.cn/v1/account/organization/{externalId}/id`
                .replace('{externalId}', encodeURIComponent(String(externalId)));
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
         *
         * @summary Update organization
         * @param {OpenapiOrganizationUpdateParam} openapiOrganizationUpdateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiOrganizationUpdateOrganization: async (openapiOrganizationUpdateParam: OpenapiOrganizationUpdateParam, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'openapiOrganizationUpdateParam' is not null or undefined
            assertParamExists('openapiOrganizationUpdateOrganization', 'openapiOrganizationUpdateParam', openapiOrganizationUpdateParam)
            const localVarPath = `/apis/brainid.tolim.cn/v1/account/organization/update`;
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
            localVarRequestOptions.data = serializeDataIfNeeded(openapiOrganizationUpdateParam, localVarRequestOptions, configuration)

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
    }
};

/**
 * OrganizationApi - functional programming interface
 */
export const OrganizationApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = OrganizationApiAxiosParamCreator(configuration)
    return {
        /**
         *
         * @summary Batch get organization details
         * @param {Array<string>} ids
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtOrganizationBatchGetOrganization(ids: Array<string>, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultListBatchOrganizationResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtOrganizationBatchGetOrganization(ids, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['OrganizationApi.mgtOrganizationBatchGetOrganization']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Create organization
         * @param {OrganizationCreateParam} organizationCreateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtOrganizationCreateOrganization(organizationCreateParam: OrganizationCreateParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtOrganizationCreateOrganization(organizationCreateParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['OrganizationApi.mgtOrganizationCreateOrganization']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Delete organization
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtOrganizationDeleteOrganization(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtOrganizationDeleteOrganization(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['OrganizationApi.mgtOrganizationDeleteOrganization']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Disable organization
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtOrganizationDisableOrganization(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtOrganizationDisableOrganization(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['OrganizationApi.mgtOrganizationDisableOrganization']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Enable organization
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtOrganizationEnableOrganization(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtOrganizationEnableOrganization(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['OrganizationApi.mgtOrganizationEnableOrganization']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Search organization tree
         * @param {string} keyWord
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtOrganizationFilterOrganizationTree(keyWord: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultListSearchOrganizationTreeResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtOrganizationFilterOrganizationTree(keyWord, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['OrganizationApi.mgtOrganizationFilterOrganizationTree']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get child organizations
         * @param {string} parentId
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtOrganizationGetChildOrganization(parentId: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultListOrganizationChildResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtOrganizationGetChildOrganization(parentId, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['OrganizationApi.mgtOrganizationGetChildOrganization']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get organization details
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtOrganizationGetOrganization(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultOrganizationResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtOrganizationGetOrganization(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['OrganizationApi.mgtOrganizationGetOrganization']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get root organization
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtOrganizationGetRootOrganization(options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultOrganizationRootResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtOrganizationGetRootOrganization(options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['OrganizationApi.mgtOrganizationGetRootOrganization']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Move organization
         * @param {string} id
         * @param {string} parentId
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtOrganizationMoveOrganization(id: string, parentId: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtOrganizationMoveOrganization(id, parentId, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['OrganizationApi.mgtOrganizationMoveOrganization']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Search organizations
         * @param {string} keyWord
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtOrganizationSearchOrganization(keyWord: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultListSearchOrganizationResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtOrganizationSearchOrganization(keyWord, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['OrganizationApi.mgtOrganizationSearchOrganization']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Update organization
         * @param {OrganizationUpdateParam} organizationUpdateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async mgtOrganizationUpdateOrganization(organizationUpdateParam: OrganizationUpdateParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultBoolean>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.mgtOrganizationUpdateOrganization(organizationUpdateParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['OrganizationApi.mgtOrganizationUpdateOrganization']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Create organization
         * @param {OpenapiOrganizationCreateParam} openapiOrganizationCreateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async openapiOrganizationCreateOrganization(openapiOrganizationCreateParam: OpenapiOrganizationCreateParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<OpenApiResponseVoid>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.openapiOrganizationCreateOrganization(openapiOrganizationCreateParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['OrganizationApi.openapiOrganizationCreateOrganization']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Delete organization
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async openapiOrganizationDeleteOrganization(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<OpenApiResponseVoid>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.openapiOrganizationDeleteOrganization(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['OrganizationApi.openapiOrganizationDeleteOrganization']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Disable organization
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async openapiOrganizationDisableOrganization(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<OpenApiResponseVoid>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.openapiOrganizationDisableOrganization(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['OrganizationApi.openapiOrganizationDisableOrganization']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Enable organization
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async openapiOrganizationEnableOrganization(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<OpenApiResponseVoid>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.openapiOrganizationEnableOrganization(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['OrganizationApi.openapiOrganizationEnableOrganization']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get child organizations by parent ID
         * @param {string} parentId
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async openapiOrganizationGetChildOrganization(parentId: string, current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<OpenApiResponsePageOrganizationChildResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.openapiOrganizationGetChildOrganization(parentId, current, pageSize, sorts, filters, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['OrganizationApi.openapiOrganizationGetChildOrganization']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get organization by ID
         * @param {string} id
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async openapiOrganizationGetOrganization(id: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<OpenApiResponseOrganizationResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.openapiOrganizationGetOrganization(id, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['OrganizationApi.openapiOrganizationGetOrganization']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Get organization ID by external ID
         * @param {string} externalId
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async openapiOrganizationGetOrganizationIdByExternalId(externalId: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<OpenApiResponseString>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.openapiOrganizationGetOrganizationIdByExternalId(externalId, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['OrganizationApi.openapiOrganizationGetOrganizationIdByExternalId']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         *
         * @summary Update organization
         * @param {OpenapiOrganizationUpdateParam} openapiOrganizationUpdateParam
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async openapiOrganizationUpdateOrganization(openapiOrganizationUpdateParam: OpenapiOrganizationUpdateParam, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<OpenApiResponseVoid>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.openapiOrganizationUpdateOrganization(openapiOrganizationUpdateParam, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['OrganizationApi.openapiOrganizationUpdateOrganization']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * OrganizationApi - factory interface
 */
export const OrganizationApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = OrganizationApiFp(configuration)
    return {
        /**
         *
         * @summary Batch get organization details
         * @param {OrganizationApiMgtOrganizationBatchGetOrganizationRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtOrganizationBatchGetOrganization(requestParameters: OrganizationApiMgtOrganizationBatchGetOrganizationRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultListBatchOrganizationResult> {
            return localVarFp.mgtOrganizationBatchGetOrganization(requestParameters.ids, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Create organization
         * @param {OrganizationApiMgtOrganizationCreateOrganizationRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtOrganizationCreateOrganization(requestParameters: OrganizationApiMgtOrganizationCreateOrganizationRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtOrganizationCreateOrganization(requestParameters.organizationCreateParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Delete organization
         * @param {OrganizationApiMgtOrganizationDeleteOrganizationRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtOrganizationDeleteOrganization(requestParameters: OrganizationApiMgtOrganizationDeleteOrganizationRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtOrganizationDeleteOrganization(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Disable organization
         * @param {OrganizationApiMgtOrganizationDisableOrganizationRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtOrganizationDisableOrganization(requestParameters: OrganizationApiMgtOrganizationDisableOrganizationRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtOrganizationDisableOrganization(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Enable organization
         * @param {OrganizationApiMgtOrganizationEnableOrganizationRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtOrganizationEnableOrganization(requestParameters: OrganizationApiMgtOrganizationEnableOrganizationRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtOrganizationEnableOrganization(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Search organization tree
         * @param {OrganizationApiMgtOrganizationFilterOrganizationTreeRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtOrganizationFilterOrganizationTree(requestParameters: OrganizationApiMgtOrganizationFilterOrganizationTreeRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultListSearchOrganizationTreeResult> {
            return localVarFp.mgtOrganizationFilterOrganizationTree(requestParameters.keyWord, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get child organizations
         * @param {OrganizationApiMgtOrganizationGetChildOrganizationRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtOrganizationGetChildOrganization(requestParameters: OrganizationApiMgtOrganizationGetChildOrganizationRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultListOrganizationChildResult> {
            return localVarFp.mgtOrganizationGetChildOrganization(requestParameters.parentId, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get organization details
         * @param {OrganizationApiMgtOrganizationGetOrganizationRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtOrganizationGetOrganization(requestParameters: OrganizationApiMgtOrganizationGetOrganizationRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultOrganizationResult> {
            return localVarFp.mgtOrganizationGetOrganization(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get root organization
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtOrganizationGetRootOrganization(options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultOrganizationRootResult> {
            return localVarFp.mgtOrganizationGetRootOrganization(options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Move organization
         * @param {OrganizationApiMgtOrganizationMoveOrganizationRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtOrganizationMoveOrganization(requestParameters: OrganizationApiMgtOrganizationMoveOrganizationRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtOrganizationMoveOrganization(requestParameters.id, requestParameters.parentId, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Search organizations
         * @param {OrganizationApiMgtOrganizationSearchOrganizationRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtOrganizationSearchOrganization(requestParameters: OrganizationApiMgtOrganizationSearchOrganizationRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultListSearchOrganizationResult> {
            return localVarFp.mgtOrganizationSearchOrganization(requestParameters.keyWord, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Update organization
         * @param {OrganizationApiMgtOrganizationUpdateOrganizationRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        mgtOrganizationUpdateOrganization(requestParameters: OrganizationApiMgtOrganizationUpdateOrganizationRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultBoolean> {
            return localVarFp.mgtOrganizationUpdateOrganization(requestParameters.organizationUpdateParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Create organization
         * @param {OrganizationApiOpenapiOrganizationCreateOrganizationRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiOrganizationCreateOrganization(requestParameters: OrganizationApiOpenapiOrganizationCreateOrganizationRequest, options?: RawAxiosRequestConfig): AxiosPromise<OpenApiResponseVoid> {
            return localVarFp.openapiOrganizationCreateOrganization(requestParameters.openapiOrganizationCreateParam, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Delete organization
         * @param {OrganizationApiOpenapiOrganizationDeleteOrganizationRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiOrganizationDeleteOrganization(requestParameters: OrganizationApiOpenapiOrganizationDeleteOrganizationRequest, options?: RawAxiosRequestConfig): AxiosPromise<OpenApiResponseVoid> {
            return localVarFp.openapiOrganizationDeleteOrganization(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Disable organization
         * @param {OrganizationApiOpenapiOrganizationDisableOrganizationRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiOrganizationDisableOrganization(requestParameters: OrganizationApiOpenapiOrganizationDisableOrganizationRequest, options?: RawAxiosRequestConfig): AxiosPromise<OpenApiResponseVoid> {
            return localVarFp.openapiOrganizationDisableOrganization(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Enable organization
         * @param {OrganizationApiOpenapiOrganizationEnableOrganizationRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiOrganizationEnableOrganization(requestParameters: OrganizationApiOpenapiOrganizationEnableOrganizationRequest, options?: RawAxiosRequestConfig): AxiosPromise<OpenApiResponseVoid> {
            return localVarFp.openapiOrganizationEnableOrganization(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get child organizations by parent ID
         * @param {OrganizationApiOpenapiOrganizationGetChildOrganizationRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiOrganizationGetChildOrganization(requestParameters: OrganizationApiOpenapiOrganizationGetChildOrganizationRequest, options?: RawAxiosRequestConfig): AxiosPromise<OpenApiResponsePageOrganizationChildResult> {
            return localVarFp.openapiOrganizationGetChildOrganization(requestParameters.parentId, requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get organization by ID
         * @param {OrganizationApiOpenapiOrganizationGetOrganizationRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiOrganizationGetOrganization(requestParameters: OrganizationApiOpenapiOrganizationGetOrganizationRequest, options?: RawAxiosRequestConfig): AxiosPromise<OpenApiResponseOrganizationResult> {
            return localVarFp.openapiOrganizationGetOrganization(requestParameters.id, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Get organization ID by external ID
         * @param {OrganizationApiOpenapiOrganizationGetOrganizationIdByExternalIdRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiOrganizationGetOrganizationIdByExternalId(requestParameters: OrganizationApiOpenapiOrganizationGetOrganizationIdByExternalIdRequest, options?: RawAxiosRequestConfig): AxiosPromise<OpenApiResponseString> {
            return localVarFp.openapiOrganizationGetOrganizationIdByExternalId(requestParameters.externalId, options).then((request) => request(axios, basePath));
        },
        /**
         *
         * @summary Update organization
         * @param {OrganizationApiOpenapiOrganizationUpdateOrganizationRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        openapiOrganizationUpdateOrganization(requestParameters: OrganizationApiOpenapiOrganizationUpdateOrganizationRequest, options?: RawAxiosRequestConfig): AxiosPromise<OpenApiResponseVoid> {
            return localVarFp.openapiOrganizationUpdateOrganization(requestParameters.openapiOrganizationUpdateParam, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for mgtOrganizationBatchGetOrganization operation in OrganizationApi.
 */
export interface OrganizationApiMgtOrganizationBatchGetOrganizationRequest {
    readonly ids: Array<string>
}

/**
 * Request parameters for mgtOrganizationCreateOrganization operation in OrganizationApi.
 */
export interface OrganizationApiMgtOrganizationCreateOrganizationRequest {
    readonly organizationCreateParam: OrganizationCreateParam
}

/**
 * Request parameters for mgtOrganizationDeleteOrganization operation in OrganizationApi.
 */
export interface OrganizationApiMgtOrganizationDeleteOrganizationRequest {
    readonly id: string
}

/**
 * Request parameters for mgtOrganizationDisableOrganization operation in OrganizationApi.
 */
export interface OrganizationApiMgtOrganizationDisableOrganizationRequest {
    readonly id: string
}

/**
 * Request parameters for mgtOrganizationEnableOrganization operation in OrganizationApi.
 */
export interface OrganizationApiMgtOrganizationEnableOrganizationRequest {
    readonly id: string
}

/**
 * Request parameters for mgtOrganizationFilterOrganizationTree operation in OrganizationApi.
 */
export interface OrganizationApiMgtOrganizationFilterOrganizationTreeRequest {
    readonly keyWord: string
}

/**
 * Request parameters for mgtOrganizationGetChildOrganization operation in OrganizationApi.
 */
export interface OrganizationApiMgtOrganizationGetChildOrganizationRequest {
    readonly parentId: string
}

/**
 * Request parameters for mgtOrganizationGetOrganization operation in OrganizationApi.
 */
export interface OrganizationApiMgtOrganizationGetOrganizationRequest {
    readonly id: string
}

/**
 * Request parameters for mgtOrganizationMoveOrganization operation in OrganizationApi.
 */
export interface OrganizationApiMgtOrganizationMoveOrganizationRequest {
    readonly id: string

    readonly parentId: string
}

/**
 * Request parameters for mgtOrganizationSearchOrganization operation in OrganizationApi.
 */
export interface OrganizationApiMgtOrganizationSearchOrganizationRequest {
    readonly keyWord: string
}

/**
 * Request parameters for mgtOrganizationUpdateOrganization operation in OrganizationApi.
 */
export interface OrganizationApiMgtOrganizationUpdateOrganizationRequest {
    readonly organizationUpdateParam: OrganizationUpdateParam
}

/**
 * Request parameters for openapiOrganizationCreateOrganization operation in OrganizationApi.
 */
export interface OrganizationApiOpenapiOrganizationCreateOrganizationRequest {
    readonly openapiOrganizationCreateParam: OpenapiOrganizationCreateParam
}

/**
 * Request parameters for openapiOrganizationDeleteOrganization operation in OrganizationApi.
 */
export interface OrganizationApiOpenapiOrganizationDeleteOrganizationRequest {
    readonly id: string
}

/**
 * Request parameters for openapiOrganizationDisableOrganization operation in OrganizationApi.
 */
export interface OrganizationApiOpenapiOrganizationDisableOrganizationRequest {
    readonly id: string
}

/**
 * Request parameters for openapiOrganizationEnableOrganization operation in OrganizationApi.
 */
export interface OrganizationApiOpenapiOrganizationEnableOrganizationRequest {
    readonly id: string
}

/**
 * Request parameters for openapiOrganizationGetChildOrganization operation in OrganizationApi.
 */
export interface OrganizationApiOpenapiOrganizationGetChildOrganizationRequest {
    readonly parentId: string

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
 * Request parameters for openapiOrganizationGetOrganization operation in OrganizationApi.
 */
export interface OrganizationApiOpenapiOrganizationGetOrganizationRequest {
    readonly id: string
}

/**
 * Request parameters for openapiOrganizationGetOrganizationIdByExternalId operation in OrganizationApi.
 */
export interface OrganizationApiOpenapiOrganizationGetOrganizationIdByExternalIdRequest {
    readonly externalId: string
}

/**
 * Request parameters for openapiOrganizationUpdateOrganization operation in OrganizationApi.
 */
export interface OrganizationApiOpenapiOrganizationUpdateOrganizationRequest {
    readonly openapiOrganizationUpdateParam: OpenapiOrganizationUpdateParam
}

/**
 * OrganizationApi - object-oriented interface
 */
export class OrganizationApi extends BaseAPI {
    /**
     *
     * @summary Batch get organization details
     * @param {OrganizationApiMgtOrganizationBatchGetOrganizationRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtOrganizationBatchGetOrganization(requestParameters: OrganizationApiMgtOrganizationBatchGetOrganizationRequest, options?: RawAxiosRequestConfig) {
        return OrganizationApiFp(this.configuration).mgtOrganizationBatchGetOrganization(requestParameters.ids, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Create organization
     * @param {OrganizationApiMgtOrganizationCreateOrganizationRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtOrganizationCreateOrganization(requestParameters: OrganizationApiMgtOrganizationCreateOrganizationRequest, options?: RawAxiosRequestConfig) {
        return OrganizationApiFp(this.configuration).mgtOrganizationCreateOrganization(requestParameters.organizationCreateParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Delete organization
     * @param {OrganizationApiMgtOrganizationDeleteOrganizationRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtOrganizationDeleteOrganization(requestParameters: OrganizationApiMgtOrganizationDeleteOrganizationRequest, options?: RawAxiosRequestConfig) {
        return OrganizationApiFp(this.configuration).mgtOrganizationDeleteOrganization(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Disable organization
     * @param {OrganizationApiMgtOrganizationDisableOrganizationRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtOrganizationDisableOrganization(requestParameters: OrganizationApiMgtOrganizationDisableOrganizationRequest, options?: RawAxiosRequestConfig) {
        return OrganizationApiFp(this.configuration).mgtOrganizationDisableOrganization(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Enable organization
     * @param {OrganizationApiMgtOrganizationEnableOrganizationRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtOrganizationEnableOrganization(requestParameters: OrganizationApiMgtOrganizationEnableOrganizationRequest, options?: RawAxiosRequestConfig) {
        return OrganizationApiFp(this.configuration).mgtOrganizationEnableOrganization(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Search organization tree
     * @param {OrganizationApiMgtOrganizationFilterOrganizationTreeRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtOrganizationFilterOrganizationTree(requestParameters: OrganizationApiMgtOrganizationFilterOrganizationTreeRequest, options?: RawAxiosRequestConfig) {
        return OrganizationApiFp(this.configuration).mgtOrganizationFilterOrganizationTree(requestParameters.keyWord, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get child organizations
     * @param {OrganizationApiMgtOrganizationGetChildOrganizationRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtOrganizationGetChildOrganization(requestParameters: OrganizationApiMgtOrganizationGetChildOrganizationRequest, options?: RawAxiosRequestConfig) {
        return OrganizationApiFp(this.configuration).mgtOrganizationGetChildOrganization(requestParameters.parentId, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get organization details
     * @param {OrganizationApiMgtOrganizationGetOrganizationRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtOrganizationGetOrganization(requestParameters: OrganizationApiMgtOrganizationGetOrganizationRequest, options?: RawAxiosRequestConfig) {
        return OrganizationApiFp(this.configuration).mgtOrganizationGetOrganization(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get root organization
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtOrganizationGetRootOrganization(options?: RawAxiosRequestConfig) {
        return OrganizationApiFp(this.configuration).mgtOrganizationGetRootOrganization(options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Move organization
     * @param {OrganizationApiMgtOrganizationMoveOrganizationRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtOrganizationMoveOrganization(requestParameters: OrganizationApiMgtOrganizationMoveOrganizationRequest, options?: RawAxiosRequestConfig) {
        return OrganizationApiFp(this.configuration).mgtOrganizationMoveOrganization(requestParameters.id, requestParameters.parentId, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Search organizations
     * @param {OrganizationApiMgtOrganizationSearchOrganizationRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtOrganizationSearchOrganization(requestParameters: OrganizationApiMgtOrganizationSearchOrganizationRequest, options?: RawAxiosRequestConfig) {
        return OrganizationApiFp(this.configuration).mgtOrganizationSearchOrganization(requestParameters.keyWord, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Update organization
     * @param {OrganizationApiMgtOrganizationUpdateOrganizationRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public mgtOrganizationUpdateOrganization(requestParameters: OrganizationApiMgtOrganizationUpdateOrganizationRequest, options?: RawAxiosRequestConfig) {
        return OrganizationApiFp(this.configuration).mgtOrganizationUpdateOrganization(requestParameters.organizationUpdateParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Create organization
     * @param {OrganizationApiOpenapiOrganizationCreateOrganizationRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public openapiOrganizationCreateOrganization(requestParameters: OrganizationApiOpenapiOrganizationCreateOrganizationRequest, options?: RawAxiosRequestConfig) {
        return OrganizationApiFp(this.configuration).openapiOrganizationCreateOrganization(requestParameters.openapiOrganizationCreateParam, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Delete organization
     * @param {OrganizationApiOpenapiOrganizationDeleteOrganizationRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public openapiOrganizationDeleteOrganization(requestParameters: OrganizationApiOpenapiOrganizationDeleteOrganizationRequest, options?: RawAxiosRequestConfig) {
        return OrganizationApiFp(this.configuration).openapiOrganizationDeleteOrganization(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Disable organization
     * @param {OrganizationApiOpenapiOrganizationDisableOrganizationRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public openapiOrganizationDisableOrganization(requestParameters: OrganizationApiOpenapiOrganizationDisableOrganizationRequest, options?: RawAxiosRequestConfig) {
        return OrganizationApiFp(this.configuration).openapiOrganizationDisableOrganization(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Enable organization
     * @param {OrganizationApiOpenapiOrganizationEnableOrganizationRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public openapiOrganizationEnableOrganization(requestParameters: OrganizationApiOpenapiOrganizationEnableOrganizationRequest, options?: RawAxiosRequestConfig) {
        return OrganizationApiFp(this.configuration).openapiOrganizationEnableOrganization(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get child organizations by parent ID
     * @param {OrganizationApiOpenapiOrganizationGetChildOrganizationRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public openapiOrganizationGetChildOrganization(requestParameters: OrganizationApiOpenapiOrganizationGetChildOrganizationRequest, options?: RawAxiosRequestConfig) {
        return OrganizationApiFp(this.configuration).openapiOrganizationGetChildOrganization(requestParameters.parentId, requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get organization by ID
     * @param {OrganizationApiOpenapiOrganizationGetOrganizationRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public openapiOrganizationGetOrganization(requestParameters: OrganizationApiOpenapiOrganizationGetOrganizationRequest, options?: RawAxiosRequestConfig) {
        return OrganizationApiFp(this.configuration).openapiOrganizationGetOrganization(requestParameters.id, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Get organization ID by external ID
     * @param {OrganizationApiOpenapiOrganizationGetOrganizationIdByExternalIdRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public openapiOrganizationGetOrganizationIdByExternalId(requestParameters: OrganizationApiOpenapiOrganizationGetOrganizationIdByExternalIdRequest, options?: RawAxiosRequestConfig) {
        return OrganizationApiFp(this.configuration).openapiOrganizationGetOrganizationIdByExternalId(requestParameters.externalId, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     *
     * @summary Update organization
     * @param {OrganizationApiOpenapiOrganizationUpdateOrganizationRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public openapiOrganizationUpdateOrganization(requestParameters: OrganizationApiOpenapiOrganizationUpdateOrganizationRequest, options?: RawAxiosRequestConfig) {
        return OrganizationApiFp(this.configuration).openapiOrganizationUpdateOrganization(requestParameters.openapiOrganizationUpdateParam, options).then((request) => request(this.axios, this.basePath));
    }
}
