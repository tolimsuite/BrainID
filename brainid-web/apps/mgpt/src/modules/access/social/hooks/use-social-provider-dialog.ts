import { useState, type FormEvent } from 'react';

import type { SocialProvider } from '@brainid/api-client';
import { toast } from '@brainid/share-ui';

import { useDiscardGuard } from '../../../../hooks/use-discard-guard';
import { useI18n } from '../../../../i18n';
import {
  createSocialProvider,
  fetchSocialProvider,
  updateSocialProvider
} from '../../../../services/social-providers';
import { describeError } from '../../../../utils/errors';
import { buildProviderPayload, emptyForm, toForm, type FormState } from '../model';

export function useSocialProviderDialog(reload: () => void) {
  const { t } = useI18n();
  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<SocialProvider | null>(null);
  const [detailLoading, setDetailLoading] = useState(false);
  const [form, setForm] = useState<FormState>(() => emptyForm());
  const [saving, setSaving] = useState(false);
  const { markClean, handleOpenChange } = useDiscardGuard(form, dialogOpen, setDialogOpen, t);

  function setField<K extends keyof FormState>(key: K, value: FormState[K]) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  function openCreate() {
    const next = emptyForm();
    setEditing(null);
    setForm(next);
    markClean(next);
    setDialogOpen(true);
  }

  function openEdit(provider: SocialProvider) {
    setEditing(provider);
    const initial = toForm(provider);
    setForm(initial);
    markClean(initial);
    setDialogOpen(true);
    if (!provider.id) {
      return;
    }
    setDetailLoading(true);
    fetchSocialProvider(provider.id)
      .then((detail) => {
        const next = toForm(detail);
        setForm(next);
        markClean(next);
      })
      .catch((error) => {
        toast.error(describeError(error, t('socialServices.detailFailed')), {
          id: 'social-provider-detail'
        });
      })
      .finally(() => setDetailLoading(false));
  }

  function close() {
    setDialogOpen(false);
  }

  function onOpenChange(next: boolean) {
    if (!saving) {
      handleOpenChange(next);
    }
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving || detailLoading) {
      return;
    }

    let payload: SocialProvider;
    try {
      payload = buildProviderPayload(form, Boolean(editing), t);
    } catch (error) {
      toast.error(describeError(error, t('socialServices.saveFailed')), {
        id: 'social-provider-save'
      });
      return;
    }

    setSaving(true);
    try {
      if (editing) {
        await updateSocialProvider(payload);
        toast.success(t('socialServices.updated'), { id: 'social-provider-save' });
      } else {
        await createSocialProvider(payload);
        toast.success(t('socialServices.created'), { id: 'social-provider-save' });
      }
      setDialogOpen(false);
      reload();
    } catch (error) {
      toast.error(describeError(error, t('socialServices.saveFailed')), {
        id: 'social-provider-save'
      });
    } finally {
      setSaving(false);
    }
  }

  return {
    dialogOpen,
    editing,
    detailLoading,
    form,
    saving,
    setField,
    openCreate,
    openEdit,
    close,
    onOpenChange,
    handleSubmit
  };
}
