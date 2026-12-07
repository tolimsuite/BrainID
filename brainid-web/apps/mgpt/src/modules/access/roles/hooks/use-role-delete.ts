import { useState, type Dispatch, type SetStateAction } from 'react';

import type { RoleView } from '@brainid/api-client';
import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { deleteRoles } from '../../../../services/roles';
import { describeError } from '../../../../utils/errors';

type UseRoleDeleteOptions = {
  rowCount: number;
  page: number;
  setPage: Dispatch<SetStateAction<number>>;
  reload(): void;
};

export function useRoleDelete({ rowCount, page, setPage, reload }: UseRoleDeleteOptions) {
  const { t } = useI18n();
  const [deleteTarget, setDeleteTarget] = useState<RoleView | null>(null);
  const [deleting, setDeleting] = useState(false);

  async function confirmDelete() {
    if (!deleteTarget || deleting) {
      return;
    }
    setDeleting(true);
    try {
      await deleteRoles(deleteTarget.id ? [deleteTarget.id] : []);
      toast.success(t('roles.deleted'), { id: 'role-delete' });
      setDeleteTarget(null);
      if (rowCount === 1 && page > 1) {
        setPage((current) => current - 1);
      } else {
        reload();
      }
    } catch (error) {
      toast.error(describeError(error, t('roles.deleteFailed')), { id: 'role-delete' });
    } finally {
      setDeleting(false);
    }
  }

  return { deleteTarget, setDeleteTarget, deleting, confirmDelete };
}
