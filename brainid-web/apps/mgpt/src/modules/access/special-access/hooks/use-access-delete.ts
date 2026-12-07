import { useState } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { deleteAccess } from '../../../../services/access-control';
import { describeError } from '../../../../utils/errors';
import type { AccessRow } from '../model';

type UseAccessDeleteOptions = {
  onDeleted(): void;
};

export function useAccessDelete({ onDeleted }: UseAccessDeleteOptions) {
  const { t } = useI18n();
  const [deleteTarget, setDeleteTarget] = useState<AccessRow | null>(null);

  function openDelete(access: AccessRow) {
    setDeleteTarget(access);
  }

  function closeDelete() {
    setDeleteTarget(null);
  }

  async function confirmDelete() {
    if (!deleteTarget?.id) {
      return;
    }
    try {
      await deleteAccess([deleteTarget.id]);
      toast.success(t('accessControl.deleted'), { id: 'access-delete' });
      setDeleteTarget(null);
      onDeleted();
    } catch (error) {
      toast.error(describeError(error, t('accessControl.deleteFailed')), {
        id: 'access-delete'
      });
    }
  }

  return {
    deleteTarget,
    openDelete,
    closeDelete,
    confirmDelete
  };
}
