import { useEffect, useMemo, useState, type FormEvent } from 'react';

import type { GroupMemberView, GroupView } from '@brainid/api-client';
import { toast } from '@brainid/share-ui';

import { i18n, useI18n } from '../../../../i18n';
import { fetchGroups } from '../../../../services/groups';
import { deleteGroupMembers, fetchGroupMembers } from '../../../../services/group-members';
import { describeError } from '../../../../utils/errors';
import { toGroupOptions } from '../model';

export function useGroupMemberList(initialGroupId?: string) {
  const { t } = useI18n();

  const [groups, setGroups] = useState<GroupView[]>([]);
  const [rows, setRows] = useState<GroupMemberView[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPage, setTotalPage] = useState(0);
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(20);
  const [searchInput, setSearchInput] = useState('');
  const [search, setSearch] = useState('');
  const [groupFilter, setGroupFilter] = useState('');
  const [reloadNonce, setReloadNonce] = useState(0);
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);

  const [deleteTarget, setDeleteTarget] = useState<GroupMemberView | null>(null);
  const [deleting, setDeleting] = useState(false);

  useEffect(() => {
    let active = true;
    fetchGroups({ pageNumber: 1, pageSize: 100 })
      .then((result) => {
        if (active) {
          const nextGroups = result.rows ?? [];
          setGroups(nextGroups);
          setGroupFilter((current) => current || initialGroupId || nextGroups[0]?.id || '');
        }
      })
      .catch(() => {
        if (active) {
          setGroups([]);
        }
      });
    return () => {
      active = false;
    };
  }, [initialGroupId]);

  useEffect(() => {
    let active = true;

    if (!groupFilter) {
      setRows([]);
      setTotal(0);
      setTotalPage(0);
      setLoading(false);
      return () => {
        active = false;
      };
    }

    setLoading(true);
    setFailed(false);

    fetchGroupMembers({
      pageNumber: page,
      pageSize,
      groupId: groupFilter,
      memberName: search || undefined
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
        const message = describeError(error, i18n.t('groupMembers.loadFailed'));
        toast.error(i18n.t('groupMembers.loadFailed'), {
          id: 'group-members-load',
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
  }, [groupFilter, page, pageSize, reloadNonce, search]);

  const groupItems = useMemo(() => toGroupOptions(groups), [groups]);

  function reload() {
    setReloadNonce((value) => value + 1);
  }

  function handleSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setPage(1);
    setSearch(searchInput.trim());
  }

  function changeGroupFilter(value: string | null) {
    if (!value) {
      return;
    }
    setGroupFilter(String(value));
    setPage(1);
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

  function requestDelete(member: GroupMemberView) {
    setDeleteTarget(member);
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
      await deleteGroupMembers(deleteTarget.id ? [deleteTarget.id] : []);
      toast.success(t('groupMembers.deleted'), { id: 'group-members-delete' });
      setDeleteTarget(null);
      if (rows.length === 1 && page > 1) {
        setPage((current) => current - 1);
      } else {
        setReloadNonce((value) => value + 1);
      }
    } catch (error) {
      toast.error(describeError(error, t('groupMembers.deleteFailed')), {
        id: 'group-members-delete'
      });
    } finally {
      setDeleting(false);
    }
  }

  return {
    groups,
    groupItems,
    rows,
    total,
    totalPage,
    page,
    pageSize,
    searchInput,
    groupFilter,
    loading,
    failed,
    setSearchInput,
    handleSearch,
    changeGroupFilter,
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
