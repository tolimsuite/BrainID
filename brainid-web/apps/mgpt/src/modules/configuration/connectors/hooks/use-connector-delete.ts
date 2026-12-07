import { useState, type Dispatch, type SetStateAction } from 'react';

import type { Connector } from '@brainid/api-client';
import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { deleteConnectors } from '../../../../services/connectors';
import { describeError } from '../../../../utils/errors';

type UseConnectorDeleteOptions = {
  rowCount: number;
  page: number;
  setPage: Dispatch<SetStateAction<number>>;
  reload(): void;
};

export function useConnectorDelete({ rowCount, page, setPage, reload }: UseConnectorDeleteOptions) {
  const { t } = useI18n();
  const [deleteTarget, setDeleteTarget] = useState<Connector | null>(null);
  const [deleting, setDeleting] = useState(false);

  async function confirmDelete() {
    if (!deleteTarget || deleting) {
      return;
    }
    setDeleting(true);
    try {
      await deleteConnectors(deleteTarget.id ? [deleteTarget.id] : []);
      toast.success(t('connectors.deleted'), { id: 'connector-delete' });
      setDeleteTarget(null);
      if (rowCount === 1 && page > 1) {
        setPage((current) => current - 1);
      } else {
        reload();
      }
    } catch (error) {
      toast.error(describeError(error, t('connectors.deleteFailed')), { id: 'connector-delete' });
    } finally {
      setDeleting(false);
    }
  }

  return { deleteTarget, setDeleteTarget, deleting, confirmDelete };
}
