import { useCallback, useEffect, useMemo, useState } from 'react';

import { toast } from '@brainid/share-ui';

import { i18n, useI18n } from '../../../../i18n';
import {
  createInvitation,
  fetchInvitations,
  revokeInvitation,
  type Invitation,
  type InvitationCreated
} from '../../../../services/lifecycle';
import { fetchOrganizationTree } from '../../../../services/organizations';
import { describeError } from '../../../../utils/errors';
import { buildOrganizationOptions, type OrganizationOption } from '../../list/user-form';

export const INVITATION_STATUS_ALL = 'all';

export function useInvitations() {
  const { t } = useI18n();
  const [rows, setRows] = useState<Invitation[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPage, setTotalPage] = useState(0);
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(20);
  const [statusFilter, setStatusFilter] = useState(INVITATION_STATUS_ALL);
  const [emailInput, setEmailInput] = useState('');
  const [email, setEmail] = useState('');
  const [reloadNonce, setReloadNonce] = useState(0);
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);
  const [organizationOptions, setOrganizationOptions] = useState<OrganizationOption[]>([]);
  const [createOpen, setCreateOpen] = useState(false);
  const [creating, setCreating] = useState(false);
  const [created, setCreated] = useState<InvitationCreated | null>(null);
  const [revokeTarget, setRevokeTarget] = useState<Invitation | null>(null);
  const [revoking, setRevoking] = useState(false);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);
    fetchInvitations(page, pageSize, {
      status: statusFilter === INVITATION_STATUS_ALL ? undefined : statusFilter,
      email: email || undefined
    })
      .then((result) => {
        if (!active) {
          return;
        }
        setRows(result.rows);
        setTotal(result.total);
        setTotalPage(result.totalPage);
      })
      .catch((error) => {
        if (!active) {
          return;
        }
        setFailed(true);
        toast.error(i18n.t('lifecycle.invitations.loadFailed'), {
          id: 'invitations-load',
          description: describeError(error, i18n.t('lifecycle.invitations.loadFailed')),
          action: {
            label: i18n.t('common.retry'),
            onClick: () => setReloadNonce((value) => value + 1)
          }
        });
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [page, pageSize, statusFilter, email, reloadNonce]);

  useEffect(() => {
    let active = true;
    fetchOrganizationTree()
      .then((tree) => {
        if (active) {
          setOrganizationOptions(buildOrganizationOptions(tree.nodes ?? []));
        }
      })
      .catch(() => {
        if (active) {
          setOrganizationOptions([]);
        }
      });
    return () => {
      active = false;
    };
  }, []);

  const statusItems = useMemo(
    () => [
      { value: INVITATION_STATUS_ALL, label: t('lifecycle.invitations.status.all') },
      { value: 'PENDING', label: t('lifecycle.invitations.status.pending') },
      { value: 'ACCEPTED', label: t('lifecycle.invitations.status.accepted') },
      { value: 'REVOKED', label: t('lifecycle.invitations.status.revoked') }
    ],
    [t]
  );

  const reload = useCallback(() => setReloadNonce((value) => value + 1), []);

  function submitSearch() {
    setPage(1);
    setEmail(emailInput.trim());
  }

  function changeStatus(value: string) {
    setStatusFilter(value);
    setPage(1);
  }

  function changePageSize(size: number) {
    setPageSize(size);
    setPage(1);
  }

  async function submitCreate(values: {
    email: string;
    orgId: string;
    ttlHours?: number;
  }): Promise<boolean> {
    if (creating) {
      return false;
    }
    setCreating(true);
    try {
      const invitation = await createInvitation(values);
      setCreated(invitation);
      setCreateOpen(false);
      reload();
      return true;
    } catch (error) {
      toast.error(describeError(error, t('lifecycle.invitations.createFailed')), {
        id: 'invitation-create'
      });
      return false;
    } finally {
      setCreating(false);
    }
  }

  async function confirmRevoke() {
    if (!revokeTarget || revoking) {
      return;
    }
    setRevoking(true);
    try {
      await revokeInvitation(revokeTarget.id);
      toast.success(t('lifecycle.invitations.revoked'), { id: 'invitation-revoke' });
      setRevokeTarget(null);
      reload();
    } catch (error) {
      toast.error(describeError(error, t('lifecycle.invitations.revokeFailed')), {
        id: 'invitation-revoke'
      });
    } finally {
      setRevoking(false);
    }
  }

  return {
    rows,
    total,
    totalPage,
    page,
    pageSize,
    statusFilter,
    emailInput,
    loading,
    failed,
    organizationOptions,
    createOpen,
    creating,
    created,
    revokeTarget,
    revoking,
    statusItems,
    setPage,
    setEmailInput,
    setCreateOpen,
    setCreated,
    setRevokeTarget,
    submitSearch,
    changeStatus,
    changePageSize,
    reload,
    submitCreate,
    confirmRevoke
  };
}
