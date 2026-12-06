import { authClient } from '../utils/client';
import { API_PREFIX } from '../utils/api-path';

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

export async function fetchUserTags(page = 1, size = 100): Promise<UserTagPage> {
  const response = await authClient.http.get<UserTagPage>(`${API_PREFIX}/user-tags`, {
    params: { page, size }
  });
  return response.data;
}

export async function createUserTag(request: UserTagRequest): Promise<UserTagView> {
  const response = await authClient.http.post<UserTagView>(`${API_PREFIX}/user-tags`, request);
  return response.data;
}

export async function updateUserTag(id: string, request: UserTagRequest): Promise<UserTagView> {
  const response = await authClient.http.put<UserTagView>(
    `${API_PREFIX}/user-tags/${encodeURIComponent(id)}`,
    request
  );
  return response.data;
}

export async function deleteUserTag(id: string): Promise<void> {
  await authClient.http.delete(`${API_PREFIX}/user-tags/${encodeURIComponent(id)}`);
}

export async function fetchUserTagsOfUser(
  userId: string,
  page = 1,
  size = 100
): Promise<UserTagPage> {
  const response = await authClient.http.get<UserTagPage>(
    `${API_PREFIX}/users/${encodeURIComponent(userId)}/tags`,
    { params: { page, size } }
  );
  return response.data;
}

export async function assignUserTag(userId: string, tagId: string): Promise<UserTagView> {
  const response = await authClient.http.post<UserTagView>(
    `${API_PREFIX}/users/${encodeURIComponent(userId)}/tags`,
    { tagId }
  );
  return response.data;
}

export async function unassignUserTag(userId: string, tagId: string): Promise<void> {
  await authClient.http.delete(
    `${API_PREFIX}/users/${encodeURIComponent(userId)}/tags/${encodeURIComponent(tagId)}`
  );
}
