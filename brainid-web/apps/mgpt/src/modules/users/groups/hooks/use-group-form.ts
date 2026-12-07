import { useEffect, useMemo, useState, type FormEvent } from 'react';

import type { GroupView, TreeNodeView } from '@brainid/api-client';
import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { fetchGroups, createGroup, updateGroup } from '../../../../services/groups';
import { fetchOrganizationTree } from '../../../../services/organizations';
import { describeError } from '../../../../utils/errors';
import { buildOrganizationOptions, type OrganizationOption } from '../../list/user-form';
import {
  GROUP_CATEGORY_DYNAMIC,
  GROUP_CATEGORY_STATIC,
  buildGroupPayload,
  emptyGroupForm,
  STATUS_ACTIVE,
  STATUS_DISABLED,
  toGroupForm,
  type GroupFormState
} from '../model';

export function useGroupForm(onSaved: () => void) {
  const { t } = useI18n();

  const [open, setOpen] = useState(false);
  const [editing, setEditing] = useState<GroupView | null>(null);
  const [form, setForm] = useState<GroupFormState>(() => emptyGroupForm());
  const [saving, setSaving] = useState(false);
  const [allGroups, setAllGroups] = useState<GroupView[]>([]);
  const [treeNodes, setTreeNodes] = useState<TreeNodeView[]>([]);

  const statusItems = useMemo(
    () => [
      { value: String(STATUS_ACTIVE), label: t('groups.status.active') },
      { value: String(STATUS_DISABLED), label: t('groups.status.disabled') }
    ],
    [t]
  );

  const categoryItems = useMemo(
    () => [
      { value: GROUP_CATEGORY_STATIC, label: t('groups.category.static') },
      { value: GROUP_CATEGORY_DYNAMIC, label: t('groups.category.dynamic') }
    ],
    [t]
  );

  const organizationOptions = useMemo<OrganizationOption[]>(
    () => buildOrganizationOptions(treeNodes),
    [treeNodes]
  );

  const parentItems = useMemo(
    () => [
      { value: '', label: t('groups.form.rootOption') },
      ...allGroups
        .filter((group) => Boolean(group.id) && group.id !== form.id)
        .map((group) => ({
          value: group.id as string,
          label: group.groupName || group.groupCode || (group.id as string)
        }))
    ],
    [allGroups, form.id, t]
  );

  function loadOptions() {
    Promise.all([
      fetchGroups({ pageNumber: 1, pageSize: 1000 }).catch(() => null),
      fetchOrganizationTree().catch(() => null)
    ]).then(([page, tree]) => {
      setAllGroups(page?.rows ?? []);
      setTreeNodes(tree?.nodes ?? []);
    });
  }

  useEffect(() => {
    loadOptions();
  }, []);

  function setField<K extends keyof GroupFormState>(key: K, value: GroupFormState[K]) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  function openCreate() {
    setEditing(null);
    setForm(emptyGroupForm());
    setOpen(true);
  }

  function openEdit(group: GroupView) {
    setEditing(group);
    setForm(toGroupForm(group));
    setOpen(true);
  }

  function closeDialog() {
    setOpen(false);
  }

  function handleOpenChange(value: boolean) {
    if (!saving) {
      setOpen(value);
    }
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving) {
      return;
    }
    const groupName = form.groupName.trim();
    if (!groupName) {
      toast.error(t('groups.form.nameRequired'), { id: 'group-form' });
      return;
    }

    const payload = buildGroupPayload({ ...form, groupName });

    setSaving(true);
    try {
      if (editing) {
        await updateGroup(payload);
        toast.success(t('groups.updated'), { id: 'group-save' });
      } else {
        await createGroup(payload);
        toast.success(t('groups.created'), { id: 'group-save' });
      }
      setOpen(false);
      loadOptions();
      onSaved();
    } catch (error) {
      toast.error(describeError(error, t('groups.saveFailed')), { id: 'group-save' });
    } finally {
      setSaving(false);
    }
  }

  return {
    open,
    editing,
    form,
    saving,
    statusItems,
    categoryItems,
    parentItems,
    organizationOptions,
    setField,
    openCreate,
    openEdit,
    closeDialog,
    handleOpenChange,
    submit
  };
}
