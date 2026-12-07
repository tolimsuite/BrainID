import { useCallback, useEffect, useState } from 'react';

import type { Synchronizer } from '@brainid/api-client';
import { toast } from '@brainid/share-ui';

import { i18n } from '../../../../i18n';
import { fetchSynchronizers } from '../../../../services/synchronizers';
import { describeError } from '../../../../utils/errors';

export const STATUS_ALL = 'all';
export const SOURCE_TYPE_ALL = 'all';

export function useSynchronizersQuery() {
  const [rows, setRows] = useState<Synchronizer[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPage, setTotalPage] = useState(0);
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(20);
  const [searchInput, setSearchInput] = useState('');
  const [search, setSearch] = useState('');
  const [sourceTypeFilter, setSourceTypeFilter] = useState(SOURCE_TYPE_ALL);
  const [statusFilter, setStatusFilter] = useState(STATUS_ALL);
  const [reloadNonce, setReloadNonce] = useState(0);
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);

    fetchSynchronizers({
      pageNumber: page,
      pageSize,
      name: search || undefined,
      sourceType: sourceTypeFilter === SOURCE_TYPE_ALL ? undefined : sourceTypeFilter,
      status: statusFilter === STATUS_ALL ? undefined : statusFilter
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
        const message = describeError(error, i18n.t('synchronizers.loadFailed'));
        toast.error(i18n.t('synchronizers.loadFailed'), {
          id: 'synchronizers-load',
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
  }, [page, pageSize, reloadNonce, search, sourceTypeFilter, statusFilter]);

  const reload = useCallback(() => setReloadNonce((value) => value + 1), []);

  function submitSearch() {
    setPage(1);
    setSearch(searchInput.trim());
  }

  function changeSourceTypeFilter(value: string) {
    setSourceTypeFilter(value);
    setPage(1);
  }

  function changeStatusFilter(value: string) {
    setStatusFilter(value);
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
    sourceTypeFilter,
    statusFilter,
    loading,
    failed,
    reload,
    submitSearch,
    changeSourceTypeFilter,
    changeStatusFilter,
    changePageSize
  };
}
