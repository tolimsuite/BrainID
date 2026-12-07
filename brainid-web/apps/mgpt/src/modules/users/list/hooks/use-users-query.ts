import { useCallback, useEffect, useState } from 'react';

import type { UserView } from '@brainid/api-client';
import { toast } from '@brainid/share-ui';

import { i18n } from '../../../../i18n';
import { fetchUsers } from '../../../../services/users';
import { describeError } from '../../../../utils/errors';

export const STATUS_ALL = 'all';
export const TAG_ALL = 'all';
export const ORG_ALL = 'all';

export function useUsersQuery() {
  const [rows, setRows] = useState<UserView[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPage, setTotalPage] = useState(0);
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(20);
  const [searchInput, setSearchInput] = useState('');
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState(STATUS_ALL);
  const [tagFilter, setTagFilter] = useState(TAG_ALL);
  const [orgFilter, setOrgFilter] = useState(ORG_ALL);
  const [reloadNonce, setReloadNonce] = useState(0);
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);

    fetchUsers({
      pageNumber: page,
      pageSize,
      username: search || undefined,
      status: statusFilter === STATUS_ALL ? undefined : Number(statusFilter),
      tagId: tagFilter === TAG_ALL ? undefined : tagFilter,
      orgId: orgFilter === ORG_ALL ? undefined : orgFilter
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
        const message = describeError(error, i18n.t('users.loadFailed'));
        toast.error(i18n.t('users.loadFailed'), {
          id: 'users-load',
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
  }, [page, pageSize, reloadNonce, search, statusFilter, tagFilter, orgFilter]);

  const reload = useCallback(() => setReloadNonce((value) => value + 1), []);

  function submitSearch() {
    setPage(1);
    setSearch(searchInput.trim());
  }

  function changeStatusFilter(value: string) {
    setStatusFilter(value);
    setPage(1);
  }

  function changeTagFilter(value: string) {
    setTagFilter(value);
    setPage(1);
  }

  function changeOrgFilter(value: string) {
    setOrgFilter(value);
    setPage(1);
  }

  function changePageSize(size: number) {
    setPageSize(size);
    setPage(1);
  }

  return {
    rows,
    total,
    totalPage,
    page,
    pageSize,
    setPage,
    searchInput,
    setSearchInput,
    search,
    statusFilter,
    tagFilter,
    orgFilter,
    loading,
    failed,
    reload,
    submitSearch,
    changeStatusFilter,
    changeTagFilter,
    changeOrgFilter,
    changePageSize
  };
}
