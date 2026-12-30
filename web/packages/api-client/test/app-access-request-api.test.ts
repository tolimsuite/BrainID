import { describe, expect, it } from 'vitest';

import { apiClient } from '../entry/api-client';
import {
  AppAccessRequestApi,
  AppAccessRequestApiAxiosParamCreator,
} from '../src/api/app-access-request-api';

describe('AppAccessRequestApi', () => {
  it('is registered on the API client', () => {
    expect(apiClient.appAccessRequest).toBeInstanceOf(AppAccessRequestApi);
  });

  it('creates an access request with a JSON body', async () => {
    const { url, options } = await AppAccessRequestApiAxiosParamCreator()
      .ucAppAccessRequestCreateAppAccessRequest({ appId: 'app-1', reason: 'need access' });
    expect(url).toBe('/apis/brainid.tolim.cn/v1/app/access_request/create');
    expect(options.method).toBe('POST');
    expect(JSON.parse(String(options.data))).toEqual({ appId: 'app-1', reason: 'need access' });
  });

  it('cancels an access request by id', async () => {
    const { url, options } = await AppAccessRequestApiAxiosParamCreator()
      .ucAppAccessRequestCancelAppAccessRequest('req/1');
    expect(url).toBe('/apis/brainid.tolim.cn/v1/app/access_request/cancel/req%2F1');
    expect(options.method).toBe('DELETE');
  });

  it('lists my access requests with paging and status filters', async () => {
    const { url, options } = await AppAccessRequestApiAxiosParamCreator()
      .ucAppAccessRequestGetMyAccessRequestList(2, 20, 'PENDING');
    expect(url).toContain('/apis/brainid.tolim.cn/v1/app/access_request/my_list?');
    expect(url).toContain('current=2');
    expect(url).toContain('pageSize=20');
    expect(url).toContain('status=PENDING');
    expect(options.method).toBe('GET');
  });

  it('lists access requests for management with app and user filters', async () => {
    const { url, options } = await AppAccessRequestApiAxiosParamCreator()
      .mgtAppAccessRequestGetAppAccessRequestList(1, 10, 'APPROVED', 'Console', 'admin');
    expect(url).toContain('/apis/brainid.tolim.cn/v1/app/access_request/list?');
    expect(url).toContain('status=APPROVED');
    expect(url).toContain('appName=Console');
    expect(url).toContain('username=admin');
    expect(options.method).toBe('GET');
  });

  it('approves and rejects access requests with review params', async () => {
    const params = AppAccessRequestApiAxiosParamCreator();
    const approved = await params.mgtAppAccessRequestApproveAppAccessRequest({ id: 'req-1', remark: 'ok' });
    expect(approved.url).toBe('/apis/brainid.tolim.cn/v1/app/access_request/approve');
    expect(approved.options.method).toBe('PUT');
    expect(JSON.parse(String(approved.options.data))).toEqual({ id: 'req-1', remark: 'ok' });

    const rejected = await params.mgtAppAccessRequestRejectAppAccessRequest({ id: 'req-2' });
    expect(rejected.url).toBe('/apis/brainid.tolim.cn/v1/app/access_request/reject');
    expect(rejected.options.method).toBe('PUT');
    expect(JSON.parse(String(rejected.options.data))).toEqual({ id: 'req-2' });
  });
});
