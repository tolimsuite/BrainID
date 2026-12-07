import { useState } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { deleteSiemTarget, type SiemTargetView } from '../../../../services/siem';
import { describeError } from '../../../../utils/errors';

type UseSiemDeleteDialogOptions = {
  rowCount: number;
  page: number;
  onPreviousPage(): void;
  onReload(): void;
};

export function useSiemDeleteDialog({
  rowCount,
  page,
  onPreviousPage,
  onReload
}: UseSiemDeleteDialogOptions) {
  const { t } = useI18n();
  const [deleteTarget, setDeleteTarget] = useState<SiemTargetView | null>(null);
  const [deleting, setDeleting] = useState(false);

  function openDelete(target: SiemTargetView) {
    setDeleteTarget(target);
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
      await deleteSiemTarget(deleteTarget.id);
      toast.success(t('siem.deleted'), { id: 'siem-delete' });
      setDeleteTarget(null);
      if (rowCount === 1 && page > 1) {
        onPreviousPage();
      } else {
        onReload();
      }
    } catch (error) {
      toast.error(describeError(error, t('siem.deleteFailed')), { id: 'siem-delete' });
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
