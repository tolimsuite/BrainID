import { useState, type FormEvent } from 'react';

import type { RoleView } from '@brainid/api-client';
import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { createRole, updateRole } from '../../../../services/roles';
import { describeError } from '../../../../utils/errors';
import { emptyForm, toForm, type FormState } from '../model';

export function useRoleEditor(reload: () => void) {
  const { t } = useI18n();
  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<RoleView | null>(null);
  const [form, setForm] = useState<FormState>(() => emptyForm());
  const [saving, setSaving] = useState(false);

  function setField<K extends keyof FormState>(key: K, value: FormState[K]) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  function openCreate() {
    setEditing(null);
    setForm(emptyForm());
    setDialogOpen(true);
  }

  function openEdit(role: RoleView) {
    setEditing(role);
    setForm(toForm(role));
    setDialogOpen(true);
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving) {
      return;
    }
    const roleName = form.roleName.trim();
    if (!roleName) {
      toast.error(t('roles.form.nameRequired'), { id: 'role-form' });
      return;
    }

    const payload: RoleView = {
      id: form.id,
      roleCode: form.roleCode.trim() || undefined,
      roleName,
      description: form.description.trim() || undefined,
      status: Number(form.status)
    };

    setSaving(true);
    try {
      if (editing) {
        await updateRole(payload);
        toast.success(t('roles.updated'), { id: 'role-save' });
      } else {
        await createRole(payload);
        toast.success(t('roles.created'), { id: 'role-save' });
      }
      setDialogOpen(false);
      reload();
    } catch (error) {
      toast.error(describeError(error, t('roles.saveFailed')), { id: 'role-save' });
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
