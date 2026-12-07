import { useEffect, useState } from 'react';

import { useNavigate } from '@tanstack/react-router';

import type { GroupView, TreeNodeView } from '@brainid/api-client';
import { toast } from '@brainid/share-ui';

import { i18n, useI18n } from '../../../../i18n';
import {
  addMemberToGroups,
  deleteGroupMembers,
  fetchGroupMemberships
} from '../../../../services/group-members';
import { fetchGroups } from '../../../../services/groups';
import { fetchOrganizationTree } from '../../../../services/organizations';
import {
  assignUserTag,
  fetchUserTags,
  fetchUserTagsOfUser,
  unassignUserTag,
  type UserTagView
} from '../../../../services/user-tags';
import {
  changeUserPassword,
  createUser,
  fetchUser,
  fetchUserByUsername,
  randomPassword,
  updateUser
} from '../../../../services/users';
import { describeError } from '../../../../utils/errors';
import {
  buildUserPayload,
  emptyUserEditorForm,
  toUserEditorForm,
  type UserEditorForm
} from '../user-form';

const GROUP_TYPE_USER = 'USER';

export function useUserEditor(userId?: string) {
  const { t } = useI18n();
  const navigate = useNavigate();
  const [form, setForm] = useState<UserEditorForm>(() => emptyUserEditorForm());
  const [treeNodes, setTreeNodes] = useState<TreeNodeView[]>([]);
  const [groups, setGroups] = useState<GroupView[]>([]);
  const [tags, setTags] = useState<UserTagView[]>([]);
  const [loading, setLoading] = useState(Boolean(userId));
  const [loadError, setLoadError] = useState('');
  const [saving, setSaving] = useState(false);
  const [generatingPassword, setGeneratingPassword] = useState(false);
  const [reloadNonce, setReloadNonce] = useState(0);
  const [initialGroupMemberIds, setInitialGroupMemberIds] = useState<Record<string, string>>({});
  const [initialTagIds, setInitialTagIds] = useState<string[]>([]);

  useEffect(() => {
    let active = true;
    Promise.all([
      fetchOrganizationTree().catch(() => null),
      fetchGroups({ pageNumber: 1, pageSize: 1000 }).catch(() => null),
      fetchUserTags(1, 100).catch(() => null)
    ]).then(([tree, groupPage, tagPage]) => {
      if (!active) {
        return;
      }
      setTreeNodes(tree?.nodes ?? []);
      setGroups(groupPage?.rows ?? []);
      setTags(tagPage?.rows ?? []);
    });
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    if (!userId) {
      setForm(emptyUserEditorForm());
      setInitialGroupMemberIds({});
      setInitialTagIds([]);
      setLoading(false);
      setLoadError('');
      return;
    }

    let active = true;
    setLoading(true);
    setLoadError('');
    fetchUser(userId)
      .then(async (user) => {
        if (!active) {
          return;
        }
        setForm(toUserEditorForm(user));
        const [memberships, userTags] = await Promise.all([
          fetchGroupMemberships({
            username: user.username,
            pageNumber: 1,
            pageSize: 1000
          }).catch(() => null),
          fetchUserTagsOfUser(user.id ?? userId, 1, 100).catch(() => null)
        ]);
        if (!active) {
          return;
        }
        const memberIds: Record<string, string> = {};
        for (const membership of memberships?.rows ?? []) {
          if (membership.groupId && membership.id) {
            memberIds[membership.groupId] = membership.id;
          }
        }
        const tagIds = (userTags?.rows ?? []).map((tag) => tag.id);
        setInitialGroupMemberIds(memberIds);
        setInitialTagIds(tagIds);
        setForm((current) => ({
          ...current,
          groupIds: Object.keys(memberIds),
          tagIds
        }));
      })
      .catch((error) => {
        if (active) {
          setLoadError(describeError(error, i18n.t('users.loadFailed')));
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });

    return () => {
      active = false;
    };
  }, [userId, reloadNonce]);

  function setField<K extends keyof UserEditorForm>(key: K, value: UserEditorForm[K]) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  async function syncAssociations(target: { id: string; username: string }) {
    const currentGroupIds = new Set(Object.keys(initialGroupMemberIds));
    const selectedGroupIds = new Set(form.groupIds);
    const groupsToAdd = [...selectedGroupIds].filter((id) => !currentGroupIds.has(id));
    const groupsToRemove = [...currentGroupIds].filter((id) => !selectedGroupIds.has(id));

    if (groupsToAdd.length > 0) {
      await addMemberToGroups({
        username: target.username,
        groupId: groupsToAdd.join(','),
        type: GROUP_TYPE_USER
      });
    }
    const membershipIds = groupsToRemove
      .map((groupId) => initialGroupMemberIds[groupId])
      .filter((id): id is string => Boolean(id));
    if (membershipIds.length > 0) {
      await deleteGroupMembers(membershipIds);
    }

    const initialTags = new Set(initialTagIds);
    const selectedTags = new Set(form.tagIds);
    const tagsToAdd = [...selectedTags].filter((id) => !initialTags.has(id));
    const tagsToRemove = [...initialTags].filter((id) => !selectedTags.has(id));
    await Promise.all(tagsToAdd.map((tagId) => assignUserTag(target.id, tagId)));
    await Promise.all(tagsToRemove.map((tagId) => unassignUserTag(target.id, tagId)));
  }

  async function generatePassword() {
    if (generatingPassword) {
      return;
    }
    setGeneratingPassword(true);
    try {
      const password = await randomPassword();
      setForm((current) => ({ ...current, password }));
      toast.success(t('users.form.passwordGenerated'), {
        id: 'user-password',
        description: password,
        duration: 8000
      });
    } catch (error) {
      toast.error(describeError(error, t('users.form.passwordGenerateFailed')), {
        id: 'user-password'
      });
    } finally {
      setGeneratingPassword(false);
    }
  }

  async function save() {
    if (saving) {
      return;
    }
    if (!form.username.trim()) {
      toast.error(t('users.form.usernameRequired'), { id: 'user-save' });
      return;
    }
    if (!form.displayName.trim()) {
      toast.error(t('users.form.displayNameRequired'), { id: 'user-save' });
      return;
    }

    setSaving(true);
    try {
      const payload = buildUserPayload(form);
      const username = form.username.trim();
      let target: { id: string; username: string };
      if (userId) {
        await updateUser(payload);
        target = { id: userId, username };
        if (form.password) {
          await changeUserPassword({
            id: userId,
            password: form.password,
            confirmPassword: form.password
          });
        }
      } else {
        await createUser({ ...payload, username });
        const created = await fetchUserByUsername(username);
        if (!created.id) {
          throw new Error(t('users.saveFailed'));
        }
        target = { id: created.id, username: created.username ?? username };
      }

      await syncAssociations(target);
      toast.success(userId ? t('users.updated') : t('users.created'), { id: 'user-save' });
      void navigate({ to: '/users/list' });
    } catch (error) {
      toast.error(describeError(error, t('users.saveFailed')), {
        id: 'user-save',
        duration: 8000
      });
    } finally {
      setSaving(false);
    }
  }

  return {
    form,
    treeNodes,
    groups,
    tags,
    loading,
    loadError,
    saving,
    generatingPassword,
    setField,
    generatePassword,
    save,
    retry: () => setReloadNonce((value) => value + 1)
  };
}
