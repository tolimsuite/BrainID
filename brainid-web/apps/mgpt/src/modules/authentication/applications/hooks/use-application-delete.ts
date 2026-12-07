import { useState } from 'react';

import type { ApplicationDto } from '@brainid/api-client';
import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { deleteApplications } from '../../../../services/applications';
import { describeError } from '../../../../utils/errors';

type UseApplicationDeleteOptions = {
  rowCount: number;
  page: number;
  onPreviousPage(): void;
  onReload(): void;
};

export function useApplicationDelete({
  rowCount,
  page,
  onPreviousPage,
  onReload
}: UseApplicationDeleteOptions) {
  const { t } = useI18n();
  const [deleteTarget, setDeleteTarget] = useState<ApplicationDto | null>(null);
  const [deleting, setDeleting] = useState(false);

  function openDelete(application: ApplicationDto) {
    setDeleteTarget(application);
  }

  function closeDelete() {
    setDeleteTarget(null);
  }

  async function confirmDelete() {
    if (!deleteTarget || deleting) {
      return;
    }
    setDeleting(true);
    try {
      await deleteApplications(deleteTarget.id ? [deleteTarget.id] : []);
      toast.success(t('applications.deleted'), { id: 'application-delete' });
      setDeleteTarget(null);
      if (rowCount === 1 && page > 1) {
        onPreviousPage();
      } else {
        onReload();
      }
    } catch (error) {
      toast.error(describeError(error, t('applications.deleteFailed')), {
        id: 'application-delete'
      });
    } finally {
      setDeleting(false);
    }
  }

  return {
    deleteTarget,
    deleting,
    openDelete,
    closeDelete,
    confirmDelete
  };
}
