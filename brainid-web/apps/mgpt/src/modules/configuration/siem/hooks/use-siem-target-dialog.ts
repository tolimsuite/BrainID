import { useState, type FormEvent } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import {
  createSiemTarget,
  updateSiemTarget,
  type SiemTargetRequest,
  type SiemTargetView
} from '../../../../services/siem';
import { describeError } from '../../../../utils/errors';
import { emptyForm, FACILITY_LIMIT, toForm, type FormState } from '../model';

type UseSiemTargetDialogOptions = {
  onSaved(): void;
};

export function useSiemTargetDialog({ onSaved }: UseSiemTargetDialogOptions) {
  const { t } = useI18n();
  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<SiemTargetView | null>(null);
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

  function openEdit(target: SiemTargetView) {
    setEditing(target);
    setForm(toForm(target));
    setDialogOpen(true);
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving) {
      return;
    }
    const name = form.name.trim();
    const host = form.host.trim();
    const port = Number(form.port);
    const facility = Number(form.facility);
    if (!name) {
      toast.error(t('siem.form.nameRequired'), { id: 'siem-form' });
      return;
    }
    if (!host) {
      toast.error(t('siem.form.hostRequired'), { id: 'siem-form' });
      return;
    }
    if (!Number.isInteger(port) || port < 1 || port > 65535) {
      toast.error(t('siem.form.portInvalid'), { id: 'siem-form' });
      return;
    }
    if (!Number.isInteger(facility) || facility < 0 || facility > FACILITY_LIMIT) {
      toast.error(t('siem.form.facilityInvalid'), { id: 'siem-form' });
      return;
    }
    if (form.tls && form.protocol !== 'TCP') {
      toast.error(t('siem.form.tlsRequiresTcp'), { id: 'siem-form' });
      return;
    }

    const payload: SiemTargetRequest = {
      name,
      host,
      port,
      protocol: form.protocol,
      format: form.format,
      facility,
      tls: form.tls,
      status: Number(form.status)
    };

    setSaving(true);
    try {
      if (editing) {
        await updateSiemTarget(editing.id, payload);
        toast.success(t('siem.updated'), { id: 'siem-save' });
      } else {
        await createSiemTarget(payload);
        toast.success(t('siem.created'), { id: 'siem-save' });
      }
      setDialogOpen(false);
      onSaved();
    } catch (error) {
      toast.error(describeError(error, t('siem.saveFailed')), { id: 'siem-save' });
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
