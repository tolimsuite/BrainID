import { useState, type FormEvent } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { mergeUsers, updateUserAuthnType } from '../../../../services/identity-tools';
import { describeError } from '../../../../utils/errors';

export function useUserTools() {
  const { t } = useI18n();
  const [mergeForm, setMergeForm] = useState({ targetUserId: '', sourceUserId: '' });
  const [merging, setMerging] = useState(false);
  const [mergeResult, setMergeResult] = useState('');
  const [authnForm, setAuthnForm] = useState({ userId: '', authnType: '0' });
  const [updatingAuthn, setUpdatingAuthn] = useState(false);

  async function submitMerge(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (merging) {
      return;
    }
    setMerging(true);
    try {
      const result = await mergeUsers(mergeForm.targetUserId.trim(), mergeForm.sourceUserId.trim());
      setMergeResult(JSON.stringify(result, null, 2));
      toast.success(t('identityTools.mergeDone'), { id: 'identity-merge' });
    } catch (error) {
      toast.error(describeError(error, t('common.saveFailed')), { id: 'identity-merge' });
    } finally {
      setMerging(false);
    }
  }

  async function submitAuthn(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (updatingAuthn) {
      return;
    }
    setUpdatingAuthn(true);
    try {
      await updateUserAuthnType(authnForm.userId.trim(), Number(authnForm.authnType));
      toast.success(t('common.updated'), { id: 'identity-authn' });
    } catch (error) {
      toast.error(describeError(error, t('common.saveFailed')), { id: 'identity-authn' });
    } finally {
      setUpdatingAuthn(false);
    }
  }

  return {
    mergeForm,
    setMergeForm,
    merging,
    mergeResult,
    submitMerge,
    authnForm,
    setAuthnForm,
    updatingAuthn,
    submitAuthn
  };
}

export type UserToolsState = ReturnType<typeof useUserTools>;
