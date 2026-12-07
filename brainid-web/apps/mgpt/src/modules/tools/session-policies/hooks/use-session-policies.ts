import { useEffect, useState } from 'react';

import { toast } from '@brainid/share-ui';

import { i18n, useI18n } from '../../../../i18n';
import {
  deleteSessionPolicy,
  fetchSessionPolicies,
  type SessionPolicyView
} from '../../../../services/session-policies';
import { describeError } from '../../../../utils/errors';

export function useSessionPolicies() {
  const { t } = useI18n();

  const [rows, setRows] = useState<SessionPolicyView[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPage, setTotalPage] = useState(0);
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(20);
  const [reloadNonce, setReloadNonce] = useState(0);
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);

  const [deleteTarget, setDeleteTarget] = useState<SessionPolicyView | null>(null);
  const [deleting, setDeleting] = useState(false);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);

    fetchSessionPolicies(page, pageSize)
      .then((result) => {
        if (!active) {
          return;
        }
        setRows(result.rows ?? []);
        setTotal(result.total ?? 0);
        setTotalPage(result.totalPage ?? 0);
      })
      .catch((error) => {
        if (!active) {
          return;
        }
        setFailed(true);
        const message = describeError(error, i18n.t('sessionPolicies.loadFailed'));
        toast.error(i18n.t('sessionPolicies.loadFailed'), {
          id: 'session-policies-load',
          description: message,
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
  }, [page, pageSize, reloadNonce]);

  function reload() {
    setReloadNonce((value) => value + 1);
  }

  function changePageSize(value: string | null) {
    if (!value) {
      return;
    }
    setPageSize(Number(value));
    setPage(1);
  }

  function goToPreviousPage() {
    setPage((current) => Math.max(1, current - 1));
  }

  function goToNextPage() {
    setPage((current) => current + 1);
  }

  function requestDelete(policy: SessionPolicyView) {
    setDeleteTarget(policy);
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
      await deleteSessionPolicy(deleteTarget.id);
      toast.success(t('sessionPolicies.deleted'), { id: 'session-policy-delete' });
      setDeleteTarget(null);
      if (rows.length === 1 && page > 1) {
        setPage((current) => current - 1);
      } else {
        setReloadNonce((value) => value + 1);
      }
    } catch (error) {
      toast.error(describeError(error, t('sessionPolicies.deleteFailed')), {
        id: 'session-policy-delete'
      });
    } finally {
      setDeleting(false);
    }
  }

  return {
    rows,
    total,
    totalPage,
    page,
    pageSize,
    loading,
    failed,
    reload,
    changePageSize,
    goToPreviousPage,
    goToNextPage,
    deleteTarget,
    deleting,
    requestDelete,
    closeDelete,
    confirmDelete
  };
}
