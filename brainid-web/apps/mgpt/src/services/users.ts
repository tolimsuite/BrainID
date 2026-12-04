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

export async function fetchUsers(query: UserQuery): Promise<PageResultUserView> {
  return unwrap((await usersApi.getUsersFetch({ query, currentUser: {} })).data);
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
