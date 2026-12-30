import { describe, expect, it } from 'vitest';

import { apiClient } from '../entry/api-client';
import { AccountApiAxiosParamCreator } from '../src/api/account-api';
import {
  AppManagementApiAxiosParamCreator,
  UcAppGetAppListLoginStateEnum,
} from '../src/api/app-management-api';
import { SessionManagementApiAxiosParamCreator } from '../src/api/session-management-api';

describe('AppManagementApi app list login state', () => {
  it('passes loginState while preserving the existing filters', async () => {
    const { url, options } = await AppManagementApiAxiosParamCreator().ucAppGetAppList(
      'Console',
      'group-1',
      'OIDC',
      UcAppGetAppListLoginStateEnum.LoggedIn,
      2,
      20
    );
    expect(url).toContain('/apis/brainid.tolim.cn/v1/app/list?');
    expect(url).toContain('name=Console');
    expect(url).toContain('groupId=group-1');
    expect(url).toContain('protocol=OIDC');
    expect(url).toContain('loginState=logged_in');
    expect(url).toContain('current=2');
    expect(url).toContain('pageSize=20');
    expect(options.method).toBe('GET');
  });
});

describe('AccountApi login records', () => {
  it('is registered on the API client', () => {
    expect(apiClient.account).toBeDefined();
  });

  it('requests login records with paging parameters', async () => {
    const { url, options } = await AccountApiAxiosParamCreator().ucAccountGetLoginRecordList(2, 50);
    expect(url).toContain('/apis/brainid.tolim.cn/v1/account/login_records?');
    expect(url).toContain('current=2');
    expect(url).toContain('pageSize=50');
    expect(options.method).toBe('GET');
    const headers = options.headers as Record<string, string>;
    expect(headers['Accept']).toBe('application/json');
  });
});

describe('SessionManagementApi remove all', () => {
  it('terminates all sessions for the selected user', async () => {
    const { url, options } = await SessionManagementApiAxiosParamCreator().mgtSessionManageRemoveAll(
      'user-1',
      'alice'
    );
    expect(url).toContain('/apis/brainid.tolim.cn/v1/session/remove_all?');
    expect(url).toContain('userId=user-1');
    expect(url).toContain('username=alice');
    expect(options.method).toBe('DELETE');
    const headers = options.headers as Record<string, string>;
    expect(headers['Accept']).toBe('application/json');
  });
});
