/* tslint:disable */
/* eslint-disable */

import type { Configuration } from '../configuration';
import type { RawAxiosRequestConfig } from 'axios';
import globalAxios from 'axios';
// @ts-ignore
import { createRequestFunction, setApiKeyToObject } from '../common';
// @ts-ignore
import { BASE_PATH, type RequestArgs, BaseAPI } from '../base';

const API = '/apis/brainid.tolim.cn/v1';

export interface AccessTokenTargetRequest {
    token?: string;
}

async function createTokenArgs(
    path: string,
    body: unknown,
    configuration: Configuration | undefined,
    options: RawAxiosRequestConfig = {},
): Promise<RequestArgs> {
    const headers: Record<string, string> = {};
    await setApiKeyToObject(headers, 'x-brainid-access-token', configuration);
    const mergedHeaders: Record<string, unknown> = { ...headers, ...(options.headers ?? {}) };
    if (body !== undefined) {
        mergedHeaders['Content-Type'] = 'application/json';
    }
    const requestOptions: RawAxiosRequestConfig = {
        method: 'POST',
        ...options,
        headers: mergedHeaders as RawAxiosRequestConfig['headers'],
    };
    if (body !== undefined) {
        requestOptions.data = body;
    }
    return { url: path, options: requestOptions };
}

export const AccessTokenControlApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        openapiIntrospectAccessToken: async (accessTokenTargetRequest?: AccessTokenTargetRequest, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> =>
            createTokenArgs(`${API}/auth/access_token/introspect`, accessTokenTargetRequest, configuration, options),
        openapiRevokeAccessToken: async (accessTokenTargetRequest?: AccessTokenTargetRequest, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> =>
            createTokenArgs(`${API}/auth/access_token/revoke`, accessTokenTargetRequest, configuration, options),
        openapiRenewAccessToken: async (options: RawAxiosRequestConfig = {}): Promise<RequestArgs> =>
            createTokenArgs(`${API}/auth/access_token/renew`, undefined, configuration, options),
    };
};

export class AccessTokenControlApi extends BaseAPI {
    public openapiIntrospectAccessToken(accessTokenTargetRequest?: AccessTokenTargetRequest, options?: RawAxiosRequestConfig) {
        return AccessTokenControlApiAxiosParamCreator(this.configuration).openapiIntrospectAccessToken(accessTokenTargetRequest, options).then((request) => createRequestFunction(request, globalAxios, BASE_PATH, this.configuration)(this.axios, this.basePath));
    }
    public openapiRevokeAccessToken(accessTokenTargetRequest?: AccessTokenTargetRequest, options?: RawAxiosRequestConfig) {
        return AccessTokenControlApiAxiosParamCreator(this.configuration).openapiRevokeAccessToken(accessTokenTargetRequest, options).then((request) => createRequestFunction(request, globalAxios, BASE_PATH, this.configuration)(this.axios, this.basePath));
    }
    public openapiRenewAccessToken(options?: RawAxiosRequestConfig) {
        return AccessTokenControlApiAxiosParamCreator(this.configuration).openapiRenewAccessToken(options).then((request) => createRequestFunction(request, globalAxios, BASE_PATH, this.configuration)(this.axios, this.basePath));
    }
}