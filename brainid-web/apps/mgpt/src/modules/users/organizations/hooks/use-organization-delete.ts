import { useState } from 'react';

import type { OrganizationView } from '@brainid/api-client';
import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { deleteOrganizations } from '../../../../services/organizations';
import { organizationErrorMessage } from '../model';

type OrganizationDeleteOptions = {
  rowCount: number;
  page: number;
  goToPreviousPage(): void;
  reload(): void;
};

export function useOrganizationDelete({
  rowCount,
  page,
  goToPreviousPage,
  reload
}: OrganizationDeleteOptions) {
  const { t } = useI18n();
  const [deleteTarget, setDeleteTarget] = useState<OrganizationView | null>(null);
  const [deleting, setDeleting] = useState(false);

  function openDelete(organization: OrganizationView) {
    setDeleteTarget(organization);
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
      await deleteOrganizations(deleteTarget.id ? [deleteTarget.id] : []);
      toast.success(t('organizations.deleted'), { id: 'organization-delete' });
      setDeleteTarget(null);
      if (rowCount === 1 && page > 1) {
        goToPreviousPage();
      } else {
        reload();
      }
    } catch (error) {
      toast.error(organizationErrorMessage(error, t('organizations.deleteFailed')), {
        id: 'organization-delete'
      });
    } finally {
      setDeleting(false);
    }
  }

  return { deleteTarget, deleting, openDelete, onOpenChange, confirmDelete };
}
