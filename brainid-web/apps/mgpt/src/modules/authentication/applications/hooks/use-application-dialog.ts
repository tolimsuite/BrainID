import { useState, type FormEvent } from 'react';

import type { ApplicationDto } from '@brainid/api-client';
import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import {
  createApplication,
  initializeApplication,
  updateApplication
} from '../../../../services/applications';
import { describeError } from '../../../../utils/errors';
import { buildApplicationPayload, emptyForm, toForm, type FormState } from '../model';

type UseApplicationDialogOptions = {
  onSaved(): void;
};

export function useApplicationDialog({ onSaved }: UseApplicationDialogOptions) {
  const { t } = useI18n();
  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<ApplicationDto | null>(null);
  const [createTemplate, setCreateTemplate] = useState<ApplicationDto | null>(null);
  const [initializing, setInitializing] = useState(false);
  const [form, setForm] = useState<FormState>(() => emptyForm());
  const [saving, setSaving] = useState(false);

  function setField<K extends keyof FormState>(key: K, value: FormState[K]) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  async function openCreate() {
    setInitializing(true);
    try {
      const template = await initializeApplication();
      setEditing(null);
      setCreateTemplate(template);
      setForm(toForm(template));
      setDialogOpen(true);
    } catch (error) {
      toast.error(describeError(error, t('applications.createFailed')), {
        id: 'application-init'
      });
    } finally {
      setInitializing(false);
    }
  }

  function openEdit(application: ApplicationDto) {
    setEditing(application);
    setCreateTemplate(null);
    setForm(toForm(application));
    setDialogOpen(true);
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving) {
      return;
    }
    const appName = form.appName.trim();
    if (!appName) {
      toast.error(t('applications.form.nameRequired'), { id: 'application-form' });
      return;
    }
    if (!form.protocol) {
      toast.error(t('applications.form.protocolRequired'), { id: 'application-form' });
      return;
    }

    const payload = buildApplicationPayload({ form, editing, createTemplate });

    setSaving(true);
    try {
      if (editing) {
        await updateApplication(payload);
        toast.success(t('applications.updated'), { id: 'application-save' });
      } else {
        await createApplication(payload);
        toast.success(t('applications.created'), { id: 'application-save' });
      }
      setDialogOpen(false);
      onSaved();
    } catch (error) {
      toast.error(describeError(error, t('applications.saveFailed')), {
        id: 'application-save'
      });
    } finally {
      setSaving(false);
    }
  }

  return {
    dialogOpen,
    setDialogOpen,
    editing,
    initializing,
    form,
    saving,
    setField,
    openCreate,
    openEdit,
    handleSubmit
  };
}
