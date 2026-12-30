import { apiClient } from '@brainid/api-client';
import type {
  PositionCreateParam,
  PositionMemberListResult,
  PositionResult,
  PositionUpdateParam
} from '@brainid/api-client';
import type { UserData } from '@brainid/site-ui';

import type { PositionListQuery, PositionMemberQuery } from './data';

interface PositionUserSource {
  id?: string;
  username?: string;
  fullName?: string;
  avatar?: string;
  orgDisplayPath?: string;
}

function toUserData(user: PositionUserSource): UserData {
  return {
    id: user.id ?? '',
    username: user.username ?? '',
    fullName: user.fullName ?? user.username ?? '',
    avatar: user.avatar,
    orgDisplayPath: user.orgDisplayPath
  };
}

export async function getPositionList(
  query: PositionListQuery = {}
): Promise<{ list: PositionResult[]; total: number }> {
  const { data } = await apiClient.position.mgtPositionGetPositionList({
    current: query.current,
    pageSize: query.pageSize,
    name: query.name,
    code: query.code,
    enabled: query.enabled
  });
  return data.success && data.result
    ? { list: data.result.list ?? [], total: data.result.pagination?.total ?? 0 }
    : { list: [], total: 0 };
}

export async function getPosition(id: string): Promise<PositionResult | undefined> {
  const { data } = await apiClient.position.mgtPositionGetPosition({ id });
  return data.success ? data.result : undefined;
}

export async function createPosition(param: PositionCreateParam) {
  const { data } = await apiClient.position.mgtPositionCreatePosition({
    positionCreateParam: param
  });
  return data;
}

export async function updatePosition(param: PositionUpdateParam) {
  const { data } = await apiClient.position.mgtPositionUpdatePosition({
    positionUpdateParam: param
  });
  return data;
}

export async function deletePosition(id: string) {
  const { data } = await apiClient.position.mgtPositionDeletePosition({ id });
  return data;
}

export async function enablePosition(id: string) {
  const { data } = await apiClient.position.mgtPositionEnablePosition({ id });
  return data;
}

export async function disablePosition(id: string) {
  const { data } = await apiClient.position.mgtPositionDisablePosition({ id });
  return data;
}

export async function getPositionMembers(
  id: string,
  query: PositionMemberQuery = {}
): Promise<{ list: PositionMemberListResult[]; total: number }> {
  const { data } = await apiClient.position.mgtPositionGetPositionMembers({
    id,
    current: query.current,
    pageSize: query.pageSize,
    fullName: query.fullName,
    keyword: query.keyword
  });
  return data.success && data.result
    ? { list: data.result.list ?? [], total: data.result.pagination?.total ?? 0 }
    : { list: [], total: 0 };
}

export async function addPositionMembers(id: string, userIds: string[]) {
  const { data } = await apiClient.position.mgtPositionAddPositionMembers({ id, userIds });
  return data;
}

export async function removePositionMembers(id: string, userIds: string[]) {
  const { data } = await apiClient.position.mgtPositionRemovePositionMembers({ id, userIds });
  return data;
}

export async function getUserPositions(id: string) {
  const { data } = await apiClient.position.mgtPositionGetUserPositions({ id });
  return data;
}

export async function searchPositionUsers(keyword?: string): Promise<UserData[]> {
  const { data } = await apiClient.userManagement.mgtUserGetUserList({
    current: 1,
    pageSize: 20,
    keyword: keyword?.trim() || undefined
  });
  const list = data.success && data.result ? (data.result.list ?? []) : [];
  return list.map((user) => toUserData(user));
}

export async function fetchPositionUsersByIds(ids: string[]): Promise<UserData[]> {
  if (ids.length === 0) {
    return [];
  }
  const { data } = await apiClient.userManagement.mgtUserBatchGetUser({ ids });
  const users = data.success ? (data.result ?? []) : [];
  return users.map((user) => toUserData(user));
}
