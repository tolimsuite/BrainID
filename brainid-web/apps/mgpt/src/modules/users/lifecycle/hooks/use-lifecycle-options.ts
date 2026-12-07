import { useEffect, useMemo, useState } from 'react';

import type { GroupView, RoleView, UserView } from '@brainid/api-client';

import { fetchGroups } from '../../../../services/groups';
import { fetchRoles } from '../../../../services/roles';
import { fetchUsers } from '../../../../services/users';

export type LifecycleOptions = ReturnType<typeof useLifecycleOptions>;

export function useLifecycleOptions() {
  const [users, setUsers] = useState<UserView[]>([]);
  const [groups, setGroups] = useState<GroupView[]>([]);
  const [roles, setRoles] = useState<RoleView[]>([]);

  useEffect(() => {
    let active = true;
    Promise.all([
      fetchUsers({ pageNumber: 1, pageSize: 500 }).catch(() => null),
      fetchGroups({ pageNumber: 1, pageSize: 500 }).catch(() => null),
      fetchRoles({ pageNumber: 1, pageSize: 500 }).catch(() => null)
    ]).then(([userPage, groupPage, rolePage]) => {
      if (!active) {
        return;
      }
      setUsers(userPage?.rows ?? []);
      setGroups(groupPage?.rows ?? []);
      setRoles(rolePage?.rows ?? []);
    });
    return () => {
      active = false;
    };
  }, []);

  const userOptions = useMemo(
    () =>
      users
        .filter((user) => Boolean(user.id))
        .map((user) => ({
          value: user.id as string,
          label: user.displayName
            ? `${user.displayName} (${user.username ?? user.id})`
            : user.username || (user.id as string)
        }))
        .sort((left, right) => left.label.localeCompare(right.label)),
    [users]
  );

  const usernameOptions = useMemo(
    () =>
      users
        .filter((user) => Boolean(user.username))
        .map((user) => ({
          value: user.username as string,
          label: user.displayName
            ? `${user.displayName} (${user.username})`
            : (user.username as string)
        }))
        .sort((left, right) => left.label.localeCompare(right.label)),
    [users]
  );

  const groupOptions = useMemo(
    () =>
      groups
        .filter((group) => Boolean(group.id))
        .map((group) => ({
          value: group.id as string,
          label: group.groupName || group.groupCode || (group.id as string)
        }))
        .sort((left, right) => left.label.localeCompare(right.label)),
    [groups]
  );

  const roleOptions = useMemo(
    () =>
      roles
        .filter((role) => Boolean(role.id))
        .map((role) => ({
          value: role.id as string,
          label: (role.roleName || role.roleCode || role.id) as string
        }))
        .sort((left, right) => left.label.localeCompare(right.label)),
    [roles]
  );

  return { userOptions, usernameOptions, groupOptions, roleOptions };
}
