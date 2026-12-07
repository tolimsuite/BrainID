import { useState } from 'react';

import type { SocialProvider } from '@brainid/api-client';
import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { deleteSocialProviders } from '../../../../services/social-providers';
import { describeError } from '../../../../utils/errors';

type SocialProviderDeleteOptions = {
  rowCount: number;
  page: number;
  goToPreviousPage(): void;
  reload(): void;
};

export function useSocialProviderDelete({
  rowCount,
  page,
  goToPreviousPage,
  reload
}: SocialProviderDeleteOptions) {
  const { t } = useI18n();
  const [deleteTarget, setDeleteTarget] = useState<SocialProvider | null>(null);
  const [deleting, setDeleting] = useState(false);

  function openDelete(provider: SocialProvider) {
    setDeleteTarget(provider);
  }

  function onOpenChange(next: boolean) {
    if (!next && !deleting) {
      setDeleteTarget(null);
    }
  }

  async function confirmDelete() {
    if (!deleteTarget || deleting) {
      return;
    }
    setDeleting(true);
    try {
      await deleteSocialProviders(deleteTarget.id ? [deleteTarget.id] : []);
      toast.success(t('socialServices.deleted'), { id: 'social-provider-delete' });
      setDeleteTarget(null);
      if (rowCount === 1 && page > 1) {
        goToPreviousPage();
      } else {
        reload();
      }
    } catch (error) {
      toast.error(describeError(error, t('socialServices.deleteFailed')), {
        id: 'social-provider-delete'
      });
    } finally {
      setDeleting(false);
    }
  }

  return { deleteTarget, deleting, openDelete, onOpenChange, confirmDelete };
}
