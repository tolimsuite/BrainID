import { useState, type FormEvent } from 'react';

import type { Connector } from '@brainid/api-client';
import { toast } from '@brainid/share-ui';

import { useDiscardGuard } from '../../../../hooks/use-discard-guard';
import { useI18n } from '../../../../i18n';
import { createConnector, fetchConnector, updateConnector } from '../../../../services/connectors';
import { describeError } from '../../../../utils/errors';
import { buildConnectorPayload, emptyForm, toForm, type FormState } from '../model';

export function useConnectorEditor(reload: () => void) {
  const { t } = useI18n();
  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<Connector | null>(null);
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

  function openEdit(connector: Connector) {
    setEditing(connector);
    const initial = toForm(connector);
    setForm(initial);
    markClean(initial);
    setDialogOpen(true);
    if (!connector.id) {
      return;
    }
    setDetailLoading(true);
    fetchConnector(connector.id)
      .then((detail) => {
        const next = toForm(detail);
        setForm(next);
        markClean(next);
      })
      .catch((error) => {
        toast.error(describeError(error, t('connectors.detailFailed')), {
          id: 'connector-detail'
        });
      })
      .finally(() => setDetailLoading(false));
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving || detailLoading) {
      return;
    }

    let payload: Connector;
    try {
      payload = buildConnectorPayload(form, t);
    } catch (error) {
      toast.error(describeError(error, t('connectors.saveFailed')), { id: 'connector-save' });
      return;
    }

    setSaving(true);
    try {
      if (editing) {
        await updateConnector(payload);
        toast.success(t('connectors.updated'), { id: 'connector-save' });
      } else {
        await createConnector(payload);
        toast.success(t('connectors.created'), { id: 'connector-save' });
      }
      setDialogOpen(false);
      reload();
    } catch (error) {
      toast.error(describeError(error, t('connectors.saveFailed')), { id: 'connector-save' });
    } finally {
      setSaving(false);
    }
  }

  return {
    dialogOpen,
    setDialogOpen,
    editing,
    detailLoading,
    form,
    saving,
    setField,
    openCreate,
    openEdit,
    handleSubmit,
    handleOpenChange
  };
}
