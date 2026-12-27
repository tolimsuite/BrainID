/* tslint:disable */
/* eslint-disable */

import type { Configuration } from '../configuration';
import type { AxiosInstance, RawAxiosRequestConfig } from 'axios';
import globalAxios from 'axios';
// @ts-ignore
import { createRequestFunction, setApiKeyToObject } from '../common';
// @ts-ignore
import { BASE_PATH, type RequestArgs, BaseAPI } from '../base';

const API = '/apis/brainid.tolim.cn/v1';

export interface IntegrationConfig {
    webhookEnabled?: boolean;
    scimEnabled?: boolean;
    exportEnabled?: boolean;
    scimBaseUrl?: string;
    supportedEvents?: Array<string>;
    exportResources?: Array<string>;
}

export interface IntegrationConfigUpdate {
    webhookEnabled?: boolean;
    scimEnabled?: boolean;
    exportEnabled?: boolean;
}

export interface WebhookRequest {
    name?: string;
    url?: string;
    secret?: string;
    eventTypes?: Array<string>;
    enabled?: boolean;
}

export interface WebhookSubscription {
    id?: string;
    name?: string;
    url?: string;
    eventTypes?: Array<string>;
    enabled?: boolean;
    createTime?: string | null;
    updateTime?: string | null;
    secret?: string;
}

function withQuery(path: string, query: Record<string, unknown>): string {
    const params = new URLSearchParams();
    for (const [key, value] of Object.entries(query)) {
        if (value === undefined || value === null || value === '') {
            continue;
        }
        params.append(key, String(value));
    }
    const suffix = params.toString();
    return suffix ? `${path}?${suffix}` : path;
}

function withId(path: string, id: string): string {
    return path.replace('{id}', encodeURIComponent(id));
}

async function createIntegrationArgs(
    method: string,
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
        method,
        ...options,
        headers: mergedHeaders as RawAxiosRequestConfig['headers'],
    };
    if (body !== undefined) {
        requestOptions.data = body;
    }
    return { url: path, options: requestOptions };
}

export const IntegrationApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        integrationGetConfig: async (options: RawAxiosRequestConfig = {}): Promise<RequestArgs> =>
            createIntegrationArgs('GET', `${API}/integration/config`, undefined, configuration, options),
        integrationUpdateConfig: async (integrationConfigUpdate: IntegrationConfigUpdate, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> =>
            createIntegrationArgs('PUT', `${API}/integration/config`, integrationConfigUpdate, configuration, options),
        integrationListWebhooks: async (options: RawAxiosRequestConfig = {}): Promise<RequestArgs> =>
            createIntegrationArgs('GET', `${API}/integration/webhooks`, undefined, configuration, options),
        integrationCreateWebhook: async (webhookRequest: WebhookRequest, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> =>
            createIntegrationArgs('POST', `${API}/integration/webhooks`, webhookRequest, configuration, options),
        integrationUpdateWebhook: async (id: string, webhookRequest: WebhookRequest, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> =>
            createIntegrationArgs('PUT', withId(`${API}/integration/webhooks/{id}`, id), webhookRequest, configuration, options),
        integrationDeleteWebhook: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> =>
            createIntegrationArgs('DELETE', withId(`${API}/integration/webhooks/{id}`, id), undefined, configuration, options),
        integrationTestWebhook: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> =>
            createIntegrationArgs('POST', withId(`${API}/integration/webhooks/{id}/test`, id), undefined, configuration, options),
        integrationListWebhookDeliveries: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> =>
            createIntegrationArgs('GET', withId(`${API}/integration/webhooks/{id}/deliveries`, id), undefined, configuration, options),
        integrationListWebhookEventTypes: async (options: RawAxiosRequestConfig = {}): Promise<RequestArgs> =>
            createIntegrationArgs('GET', `${API}/integration/webhooks/event_types`, undefined, configuration, options),
        integrationScimServiceProviderConfig: async (options: RawAxiosRequestConfig = {}): Promise<RequestArgs> =>
            createIntegrationArgs('GET', `${API}/integration/scim/v2/ServiceProviderConfig`, undefined, configuration, options),
        integrationScimListUsers: async (filter?: string, startIndex?: number, count?: number, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> =>
            createIntegrationArgs('GET', withQuery(`${API}/integration/scim/v2/Users`, { filter, startIndex, count }), undefined, configuration, options),
        integrationScimGetUser: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> =>
            createIntegrationArgs('GET', withId(`${API}/integration/scim/v2/Users/{id}`, id), undefined, configuration, options),
        integrationScimListGroups: async (filter?: string, startIndex?: number, count?: number, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> =>
            createIntegrationArgs('GET', withQuery(`${API}/integration/scim/v2/Groups`, { filter, startIndex, count }), undefined, configuration, options),
        integrationScimGetGroup: async (id: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> =>
            createIntegrationArgs('GET', withId(`${API}/integration/scim/v2/Groups/{id}`, id), undefined, configuration, options),
        integrationExportResource: async (resource: string, updatedSince?: string, offset?: number, limit?: number, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> =>
            createIntegrationArgs('GET', withQuery(`${API}/integration/export/${encodeURIComponent(resource)}`, { updatedSince, offset, limit }), undefined, configuration, options),
    };
};

export class IntegrationApi extends BaseAPI {
    public integrationGetConfig(options?: RawAxiosRequestConfig) {
        return IntegrationApiAxiosParamCreator(this.configuration).integrationGetConfig(options).then((request) => createRequestFunction(request, globalAxios, BASE_PATH, this.configuration)(this.axios, this.basePath));
    }
    public integrationUpdateConfig(integrationConfigUpdate: IntegrationConfigUpdate, options?: RawAxiosRequestConfig) {
        return IntegrationApiAxiosParamCreator(this.configuration).integrationUpdateConfig(integrationConfigUpdate, options).then((request) => createRequestFunction(request, globalAxios, BASE_PATH, this.configuration)(this.axios, this.basePath));
    }
    public integrationListWebhooks(options?: RawAxiosRequestConfig) {
        return IntegrationApiAxiosParamCreator(this.configuration).integrationListWebhooks(options).then((request) => createRequestFunction(request, globalAxios, BASE_PATH, this.configuration)(this.axios, this.basePath));
    }
    public integrationCreateWebhook(webhookRequest: WebhookRequest, options?: RawAxiosRequestConfig) {
        return IntegrationApiAxiosParamCreator(this.configuration).integrationCreateWebhook(webhookRequest, options).then((request) => createRequestFunction(request, globalAxios, BASE_PATH, this.configuration)(this.axios, this.basePath));
    }
    public integrationUpdateWebhook(id: string, webhookRequest: WebhookRequest, options?: RawAxiosRequestConfig) {
        return IntegrationApiAxiosParamCreator(this.configuration).integrationUpdateWebhook(id, webhookRequest, options).then((request) => createRequestFunction(request, globalAxios, BASE_PATH, this.configuration)(this.axios, this.basePath));
    }
    public integrationDeleteWebhook(id: string, options?: RawAxiosRequestConfig) {
        return IntegrationApiAxiosParamCreator(this.configuration).integrationDeleteWebhook(id, options).then((request) => createRequestFunction(request, globalAxios, BASE_PATH, this.configuration)(this.axios, this.basePath));
    }
    public integrationTestWebhook(id: string, options?: RawAxiosRequestConfig) {
        return IntegrationApiAxiosParamCreator(this.configuration).integrationTestWebhook(id, options).then((request) => createRequestFunction(request, globalAxios, BASE_PATH, this.configuration)(this.axios, this.basePath));
    }
    public integrationListWebhookDeliveries(id: string, options?: RawAxiosRequestConfig) {
        return IntegrationApiAxiosParamCreator(this.configuration).integrationListWebhookDeliveries(id, options).then((request) => createRequestFunction(request, globalAxios, BASE_PATH, this.configuration)(this.axios, this.basePath));
    }
    public integrationListWebhookEventTypes(options?: RawAxiosRequestConfig) {
        return IntegrationApiAxiosParamCreator(this.configuration).integrationListWebhookEventTypes(options).then((request) => createRequestFunction(request, globalAxios, BASE_PATH, this.configuration)(this.axios, this.basePath));
    }
    public integrationScimServiceProviderConfig(options?: RawAxiosRequestConfig) {
        return IntegrationApiAxiosParamCreator(this.configuration).integrationScimServiceProviderConfig(options).then((request) => createRequestFunction(request, globalAxios, BASE_PATH, this.configuration)(this.axios, this.basePath));
    }
    public integrationScimListUsers(filter?: string, startIndex?: number, count?: number, options?: RawAxiosRequestConfig) {
        return IntegrationApiAxiosParamCreator(this.configuration).integrationScimListUsers(filter, startIndex, count, options).then((request) => createRequestFunction(request, globalAxios, BASE_PATH, this.configuration)(this.axios, this.basePath));
    }
    public integrationScimGetUser(id: string, options?: RawAxiosRequestConfig) {
        return IntegrationApiAxiosParamCreator(this.configuration).integrationScimGetUser(id, options).then((request) => createRequestFunction(request, globalAxios, BASE_PATH, this.configuration)(this.axios, this.basePath));
    }
    public integrationScimListGroups(filter?: string, startIndex?: number, count?: number, options?: RawAxiosRequestConfig) {
        return IntegrationApiAxiosParamCreator(this.configuration).integrationScimListGroups(filter, startIndex, count, options).then((request) => createRequestFunction(request, globalAxios, BASE_PATH, this.configuration)(this.axios, this.basePath));
    }
    public integrationScimGetGroup(id: string, options?: RawAxiosRequestConfig) {
        return IntegrationApiAxiosParamCreator(this.configuration).integrationScimGetGroup(id, options).then((request) => createRequestFunction(request, globalAxios, BASE_PATH, this.configuration)(this.axios, this.basePath));
    }
    public integrationExportResource(resource: string, updatedSince?: string, offset?: number, limit?: number, options?: RawAxiosRequestConfig) {
        return IntegrationApiAxiosParamCreator(this.configuration).integrationExportResource(resource, updatedSince, offset, limit, options).then((request) => createRequestFunction(request, globalAxios, BASE_PATH, this.configuration)(this.axios, this.basePath));
    }
}