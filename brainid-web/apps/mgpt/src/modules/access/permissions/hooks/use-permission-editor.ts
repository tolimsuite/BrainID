import { useState, type FormEvent } from 'react';

import type { ResourceView } from '@brainid/api-client';
import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { createResource, updateResource } from '../../../../services/resources';
import { describeError } from '../../../../utils/errors';
import { emptyForm, toForm, type FormState } from '../model';

type UsePermissionEditorOptions = {
  appId: string;
  appName: string;
  reload(): void;
};

export function usePermissionEditor({ appId, appName, reload }: UsePermissionEditorOptions) {
  const { t } = useI18n();
  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<ResourceView | null>(null);
  const [form, setForm] = useState<FormState>(() => emptyForm());
  const [saving, setSaving] = useState(false);

  function setField<K extends keyof FormState>(key: K, value: FormState[K]) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  function openCreate() {
    if (!appId) {
      toast.error(t('permissions.selectAppRequired'), { id: 'permission-app' });
      return;
    }
    setEditing(null);
    setForm(emptyForm(appId, appName));
    setDialogOpen(true);
  }

  function openEdit(resource: ResourceView) {
    setEditing(resource);
    setForm(toForm(resource, appId, appName));
    setDialogOpen(true);
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving) {
      return;
    }
    const resourceName = form.resourceName.trim();
    const permission = form.permission.trim();
    if (!resourceName) {
      toast.error(t('permissions.form.nameRequired'), { id: 'permission-form' });
      return;
    }
    if (!permission) {
      toast.error(t('permissions.form.permissionRequired'), { id: 'permission-form' });
      return;
    }

    const payload: ResourceView = {
      ...(editing ?? {}),
      id: editing?.id,
      appId: form.appId,
      appName: form.appName,
      resourceName,
      permission,
      resourceType: form.resourceType,
      resourceUrl: form.resourceUrl.trim() || undefined,
      resourceAction: form.resourceAction.trim() || undefined,
      parentId: form.parentId || undefined,
      parentName: form.parentName || undefined,
      description: form.description.trim() || undefined,
      status: form.status
    };

    setSaving(true);
    try {
      if (editing) {
        await updateResource(payload);
        toast.success(t('permissions.updated'), { id: 'permission-save' });
      } else {
        await createResource(payload);
        toast.success(t('permissions.created'), { id: 'permission-save' });
      }
      setDialogOpen(false);
      reload();
    } catch (error) {
      toast.error(describeError(error, t('permissions.saveFailed')), {
        id: 'permission-save'
      });
    } finally {
      setSaving(false);
    }
  }

  return {
    dialogOpen,
    setDialogOpen,
    editing,
    form,
    saving,
    setField,
    openCreate,
    openEdit,
    handleSubmit
  };
}
