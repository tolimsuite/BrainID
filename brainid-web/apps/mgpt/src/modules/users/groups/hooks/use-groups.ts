import { useEffect, useState, type FormEvent } from 'react';

import type { GroupView } from '@brainid/api-client';
import { toast } from '@brainid/share-ui';

import { i18n, useI18n } from '../../../../i18n';
import { deleteGroups, fetchGroups } from '../../../../services/groups';
import { describeError } from '../../../../utils/errors';

export function useGroups() {
  const { t } = useI18n();

  const [rows, setRows] = useState<GroupView[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPage, setTotalPage] = useState(0);
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(20);
  const [searchInput, setSearchInput] = useState('');
  const [search, setSearch] = useState('');
  const [reloadNonce, setReloadNonce] = useState(0);
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);

  const [deleteTarget, setDeleteTarget] = useState<GroupView | null>(null);
  const [deleting, setDeleting] = useState(false);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);

    fetchGroups({
      pageNumber: page,
      pageSize,
      groupName: search || undefined
    })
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
        const message = describeError(error, i18n.t('groups.loadFailed'));
        toast.error(i18n.t('groups.loadFailed'), {
          id: 'groups-load',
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
  }, [page, pageSize, reloadNonce, search]);

  function reload() {
    setReloadNonce((value) => value + 1);
  }

  function handleSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setPage(1);
    setSearch(searchInput.trim());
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

  function requestDelete(group: GroupView) {
    setDeleteTarget(group);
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
      await deleteGroups(deleteTarget.id ? [deleteTarget.id] : []);
      toast.success(t('groups.deleted'), { id: 'group-delete' });
      setDeleteTarget(null);
      if (rows.length === 1 && page > 1) {
        setPage((current) => current - 1);
      } else {
        setReloadNonce((value) => value + 1);
      }
    } catch (error) {
      toast.error(describeError(error, t('groups.deleteFailed')), { id: 'group-delete' });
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
    searchInput,
    loading,
    failed,
    setSearchInput,
    handleSearch,
    changePageSize,
    goToPreviousPage,
    goToNextPage,
    reload,
    deleteTarget,
    deleting,
    requestDelete,
    closeDelete,
    confirmDelete
  };
}
