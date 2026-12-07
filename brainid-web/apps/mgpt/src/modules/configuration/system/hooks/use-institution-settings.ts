import { useEffect, useState, type FormEvent } from 'react';

import type { InstitutionView } from '@brainid/api-client';
import { toast } from '@brainid/share-ui';

import { i18n, useI18n } from '../../../../i18n';
import { fetchInstitution, updateInstitution } from '../../../../services/institutions';
import { describeError } from '../../../../utils/errors';
import {
  emptyInstitutionForm,
  toInstitutionForm,
  toInstitutionPayload,
  type InstitutionForm
} from '../model';

export function useInstitutionSettings() {
  const { t } = useI18n();

  const [form, setForm] = useState<InstitutionForm>(() => emptyInstitutionForm());
  const [saved, setSaved] = useState<InstitutionView | null>(null);
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);
  const [saving, setSaving] = useState(false);
  const [reloadNonce, setReloadNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);

    fetchInstitution()
      .then((institution) => {
        if (!active) {
          return;
        }
        setSaved(institution);
        setForm(toInstitutionForm(institution));
      })
      .catch((error) => {
        if (!active) {
          return;
        }
        setFailed(true);
        toast.error(describeError(error, i18n.t('institutionSettings.loadFailed')), {
          id: 'institution-load',
          action: {
            label: i18n.t('common.retry'),
            onClick: () => setReloadNonce((value) => value + 1)
          }
        });
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });

    return () => {
      active = false;
    };
  }, [reloadNonce]);

  function reload() {
    setReloadNonce((value) => value + 1);
  }

  function setField<K extends keyof InstitutionForm>(key: K, value: InstitutionForm[K]) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  function handleReset() {
    if (saved) {
      setForm(toInstitutionForm(saved));
    }
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving) {
      return;
    }
    if (!form.name.trim()) {
      toast.error(t('institutionSettings.nameRequired'), { id: 'institution-save' });
      return;
    }

    const payload = toInstitutionPayload(form);
    setSaving(true);
    try {
      await updateInstitution(payload);
      setSaved(payload);
      toast.success(t('institutionSettings.saved'), { id: 'institution-save' });
    } catch (error) {
      toast.error(describeError(error, t('institutionSettings.saveFailed')), {
        id: 'institution-save'
      });
    } finally {
      setSaving(false);
    }
  }

  return {
    form,
    canReset: Boolean(saved),
    loading,
    failed,
    saving,
    setField,
    reload,
    handleReset,
    handleSubmit
  };
}
