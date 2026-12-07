import { useMemo, useState, type FormEvent } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import {
  createSessionPolicy,
  updateSessionPolicy,
  type SessionPolicyView
} from '../../../../services/session-policies';
import { describeError } from '../../../../utils/errors';
import {
  emptySessionPolicyForm,
  sessionPolicyFormError,
  STATUS_ACTIVE,
  STATUS_DISABLED,
  toSessionPolicyForm,
  type SessionPolicyFormState
} from '../model';

export function useSessionPolicyForm(onSaved: () => void) {
  const { t } = useI18n();

  const [open, setOpen] = useState(false);
  const [editing, setEditing] = useState<SessionPolicyView | null>(null);
  const [form, setForm] = useState<SessionPolicyFormState>(() => emptySessionPolicyForm());
  const [saving, setSaving] = useState(false);

  const statusItems = useMemo(
    () => [
      { value: String(STATUS_ACTIVE), label: t('sessionPolicies.status.active') },
      { value: String(STATUS_DISABLED), label: t('sessionPolicies.status.disabled') }
    ],
    [t]
  );

  function setField<K extends keyof SessionPolicyFormState>(
    key: K,
    value: SessionPolicyFormState[K]
  ) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  function openCreate() {
    setEditing(null);
    setForm(emptySessionPolicyForm());
    setOpen(true);
  }

  function openEdit(policy: SessionPolicyView) {
    setEditing(policy);
    setForm(toSessionPolicyForm(policy));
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
    const invalidKey = sessionPolicyFormError(form);
    if (invalidKey) {
      toast.error(t(invalidKey), { id: 'session-policy-form' });
      return;
    }

    const payload = {
      maxConcurrent: Number(form.maxConcurrent),
      idleTimeoutSeconds: Number(form.idleTimeoutSeconds),
      absoluteTimeoutSeconds: Number(form.absoluteTimeoutSeconds),
      status: Number(form.status)
    };

    setSaving(true);
    try {
      if (editing) {
        await updateSessionPolicy(editing.id, payload);
        toast.success(t('sessionPolicies.updated'), { id: 'session-policy-save' });
      } else {
        await createSessionPolicy(payload);
        toast.success(t('sessionPolicies.created'), { id: 'session-policy-save' });
      }
      setOpen(false);
      onSaved();
    } catch (error) {
      toast.error(describeError(error, t('sessionPolicies.saveFailed')), {
        id: 'session-policy-save'
      });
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
    setField,
    openCreate,
    openEdit,
    closeDialog,
    handleOpenChange,
    submit
  };
}
