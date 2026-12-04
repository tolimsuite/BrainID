import {
  GroupsApi,
  type GroupQuery,
  type GroupView,
  type PageResultGroupView
} from '@brainid/api-client';
import { unwrap } from '@brainid/authentication';

import { authClient } from '../utils/client';

const groupsApi = new GroupsApi(undefined, '', authClient.http);

export async function fetchGroups(query: GroupQuery): Promise<PageResultGroupView> {
  return unwrap((await groupsApi.getAccessGroupsFetchEndpoint({ query, currentUser: {} })).data);
}

export async function createGroup(group: GroupView): Promise<void> {
  unwrap((await groupsApi.postAccessGroupsAddEndpoint({ currentUser: {}, groupView: group })).data);
}

export async function updateGroup(group: GroupView): Promise<void> {
  unwrap(
    (await groupsApi.putAccessGroupsUpdateEndpoint({ currentUser: {}, groupView: group })).data
  );
}

export async function deleteGroups(ids: string[]): Promise<void> {
  unwrap((await groupsApi.deleteAccessGroupsDeleteEndpoint({ ids, currentUser: {} })).data);
}
