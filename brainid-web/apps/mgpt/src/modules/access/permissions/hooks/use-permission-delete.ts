import { useState, type Dispatch, type SetStateAction } from 'react';

import type { ResourceView } from '@brainid/api-client';
import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { deleteResources } from '../../../../services/resources';
import { describeError } from '../../../../utils/errors';

type UsePermissionDeleteOptions = {
  rowCount: number;
  page: number;
  setPage: Dispatch<SetStateAction<number>>;
  reload(): void;
};

export function usePermissionDelete({
  rowCount,
  page,
  setPage,
  reload
}: UsePermissionDeleteOptions) {
  const { t } = useI18n();
  const [deleteTarget, setDeleteTarget] = useState<ResourceView | null>(null);
  const [deleting, setDeleting] = useState(false);

  async function confirmDelete() {
    if (!deleteTarget || deleting) {
      return;
    }
    setDeleting(true);
    try {
      await deleteResources(deleteTarget.id ? [deleteTarget.id] : []);
      toast.success(t('permissions.deleted'), { id: 'permission-delete' });
      setDeleteTarget(null);
      if (rowCount === 1 && page > 1) {
        setPage((current) => current - 1);
      } else {
        reload();
      }
    } catch (error) {
      toast.error(describeError(error, t('permissions.deleteFailed')), {
        id: 'permission-delete'
      });
    } finally {
      setDeleting(false);
    }
  }

  return { deleteTarget, setDeleteTarget, deleting, confirmDelete };
}
