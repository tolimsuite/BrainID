import {
  GroupMembersApi,
  type GroupMemberQuery,
  type GroupMemberView,
  type PageResultGroupMemberView
} from '@brainid/api-client';
import { unwrap } from '@brainid/authentication';

import { authClient } from '../utils/client';

const groupMembersApi = new GroupMembersApi(undefined, '', authClient.http);

export async function fetchGroupMembers(
  query: GroupMemberQuery
): Promise<PageResultGroupMemberView> {
  return unwrap(
    (await groupMembersApi.getAccessGroupmembersFetchEndpoint({ query, currentUser: {} })).data
  );
}

export async function fetchGroupMembersNotIn(
  query: GroupMemberQuery
): Promise<PageResultGroupMemberView> {
  return unwrap(
    (await groupMembersApi.getAccessGroupmembersMemberNotInEndpoint({ query, currentUser: {} }))
      .data
  );
}

export async function fetchGroupMemberships(
  query: GroupMemberQuery
): Promise<PageResultGroupMemberView> {
  return unwrap(
    (await groupMembersApi.getAccessGroupmembersMemberInEndpoint({ query, currentUser: {} })).data
  );
}

export async function addGroupMembers(member: GroupMemberView): Promise<void> {
  unwrap(
    (
      await groupMembersApi.postAccessGroupmembersAddEndpoint({
        currentUser: {},
        groupMemberView: member
      })
    ).data
  );
}

export async function addMemberToGroups(member: GroupMemberView): Promise<void> {
  unwrap(
    (
      await groupMembersApi.postAccessGroupmembersAddMember2GroupsEndpoint({
        currentUser: {},
        groupMemberView: member
      })
    ).data
  );
}

export async function deleteGroupMembers(ids: string[]): Promise<void> {
  unwrap(
    (await groupMembersApi.deleteAccessGroupmembersDeleteEndpoint({ ids, currentUser: {} })).data
  );
}
