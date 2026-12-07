import {
  UsersApi,
  type PageResultUserView,
  type UserChangePasswordRequest,
  type UserQuery,
  type UserView
} from '@brainid/api-client';
import { unwrap } from '@brainid/authentication';

import { authClient } from '../utils/client';

const usersApi = new UsersApi(undefined, '', authClient.http);

export type UserListQuery = UserQuery & { tagId?: string };

export async function fetchUsers(query: UserListQuery): Promise<PageResultUserView> {
  return unwrap((await usersApi.getUsersFetch({ query, currentUser: {} })).data);
}

export async function fetchUser(id: string): Promise<UserView> {
  return unwrap((await usersApi.getUsersGetById({ id, currentUser: {} })).data);
}

export async function fetchUserByUsername(username: string): Promise<UserView> {
  return unwrap(
    (await usersApi.getUsersGetByUsernameByUsername({ username, currentUser: {} })).data
  );
}

export async function createUser(user: UserView): Promise<void> {
  unwrap((await usersApi.postUsersAdd({ currentUser: {}, userView: user })).data);
}

export async function updateUser(user: UserView): Promise<void> {
  unwrap((await usersApi.putUsersUpdate({ currentUser: {}, userView: user })).data);
}

export async function deleteUsers(ids: string[]): Promise<void> {
  unwrap((await usersApi.deleteUsersDelete({ ids, currentUser: {} })).data);
}

export async function importUsers(file: File, updateExist: boolean): Promise<void> {
  const form = new FormData();
  form.append('excelFile', file);
  form.append('updateExist', updateExist ? 'true' : 'false');
  const response = await authClient.http.post('/apis/brainid.tolim.cn/v1alpha1/users/import', form);
  unwrap(response.data);
}

export async function randomPassword(): Promise<string> {
  return unwrap((await usersApi.getUsersRandomPassword()).data);
}

export async function changeUserPassword(request: UserChangePasswordRequest): Promise<void> {
  unwrap(
    (
      await usersApi.putUsersChangePassword({
        currentUser: {},
        userChangePasswordRequest: request
      })
    ).data
  );
}

export async function updateUserStatus(query: UserQuery): Promise<void> {
  unwrap((await usersApi.postUsersUpdateStatus({ request: query, currentUser: {} })).data);
}

export interface UserExportQuery {
  username?: string;
  displayName?: string;
  employeeNumber?: string;
  userType?: string;
  departmentId?: string;
  email?: string;
  mobile?: string;
  orgId?: string;
  status?: number;
  tagId?: string;
}

export interface UserExportResult {
  blob: Blob;
  fileName?: string;
}

export async function exportUsers(query: UserExportQuery): Promise<UserExportResult> {
  const response = await usersApi.getUsersExport(
    { query, currentUser: {} },
    { responseType: 'blob' }
  );
  const disposition = String(response.headers['content-disposition'] ?? '');
  const match = /filename="?([^";]+)"?/i.exec(disposition);
  return { blob: response.data as Blob, fileName: match?.[1] };
}

export interface ImpersonationRequest {
  reason: string;
  ttlSeconds?: number;
}

export interface ImpersonationTicketView {
  ticket: string;
  targetUserId: string;
  expiresInSeconds: number;
}

export async function impersonateUser(
  userId: string,
  request: ImpersonationRequest
): Promise<ImpersonationTicketView> {
  const response = await usersApi.postUsersByIdImpersonate({
    id: userId,
    currentUser: {},
    impersonationRequest: request
  });
  return response.data as ImpersonationTicketView;
}
