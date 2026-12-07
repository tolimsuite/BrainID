import { DefaultApi, UsersApi } from '@brainid/api-client';

import { authClient } from '../utils/client';
import { API_PREFIX } from './http';

const defaultApi = new DefaultApi(undefined, '', authClient.http);
const usersApi = new UsersApi(undefined, '', authClient.http);

export interface UserTagView {
  id: string;
  name: string;
  color?: string;
  status: number;
  createdBy?: string;
  createdDate?: string;
}

export interface UserTagPage {
  page: number;
  total: number;
  totalPage: number;
  records: number;
  rows: UserTagView[];
}

export interface UserTagRequest {
  name: string;
  color?: string;
  status?: number;
}

export async function fetchUserTags(page = 1, size = 100, name?: string): Promise<UserTagPage> {
  const response = await authClient.http.get(`${API_PREFIX}/user-tags`, {
    params: { page, size, name: name || undefined }
  });
  return response.data as UserTagPage;
}

export async function createUserTag(request: UserTagRequest): Promise<UserTagView> {
  const response = await defaultApi.postUserTags({
    currentUser: {},
    userTagRequest: request
  });
  return response.data as UserTagView;
}

export async function updateUserTag(id: string, request: UserTagRequest): Promise<UserTagView> {
  const response = await defaultApi.putUserTagsById({
    id,
    currentUser: {},
    userTagRequest: request
  });
  return response.data as UserTagView;
}

export async function deleteUserTag(id: string): Promise<void> {
  await defaultApi.deleteUserTagsById({ id, currentUser: {} });
}

export async function fetchUserTagsOfUser(
  userId: string,
  page = 1,
  size = 100
): Promise<UserTagPage> {
  const response = await usersApi.getUsersByIdTags({
    id: userId,
    currentUser: {},
    page,
    size
  });
  return response.data as UserTagPage;
}

export async function assignUserTag(userId: string, tagId: string): Promise<UserTagView> {
  const response = await usersApi.postUsersByIdTags({
    id: userId,
    currentUser: {},
    userTagAssignmentRequest: { tagId }
  });
  return response.data as UserTagView;
}

export async function unassignUserTag(userId: string, tagId: string): Promise<void> {
  await usersApi.deleteUsersByIdTagsByTagId({ id: userId, tagId, currentUser: {} });
}
