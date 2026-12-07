import { useState, type FormEvent } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { rotateSigningKey } from '../../../../services/signing-keys';
import { describeError } from '../../../../utils/errors';
import { DEFAULT_ROTATE_KEY_FORM, type RotateKeyForm } from '../model';

export function useRotateKeyDialog(onRotated: () => void) {
  const { t } = useI18n();
  const [open, setOpen] = useState(false);
  const [form, setForm] = useState<RotateKeyForm>(DEFAULT_ROTATE_KEY_FORM);
  const [rotating, setRotating] = useState(false);

  function openDialog() {
    setOpen(true);
  }

  function closeDialog() {
    setOpen(false);
  }

  function handleOpenChange(next: boolean) {
    if (!rotating) {
      setOpen(next);
    }
  }

  function updateForm(patch: Partial<RotateKeyForm>) {
    setForm((current) => ({ ...current, ...patch }));
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (rotating) {
      return;
    }
    setRotating(true);
    try {
      await rotateSigningKey({
        purpose: form.purpose,
        algorithm: form.algorithm,
        name: form.name.trim() || undefined
      });
      toast.success(t('signingKeys.rotated'), { id: 'signing-key-rotate' });
      setOpen(false);
      onRotated();
    } catch (error) {
      toast.error(describeError(error, t('common.saveFailed')), { id: 'signing-key-rotate' });
    } finally {
      setRotating(false);
    }
  }

  return {
    open,
    form,
    rotating,
    openDialog,
    closeDialog,
    handleOpenChange,
    updateForm,
    submit
  };
}
