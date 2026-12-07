import { useCallback, useEffect, useState } from 'react';

import type { ApplicationDto } from '@brainid/api-client';
import { toast } from '@brainid/share-ui';

import { i18n } from '../../../../i18n';
import { fetchApplications } from '../../../../services/applications';
import { describeError } from '../../../../utils/errors';
import { STATUS_ALL } from '../model';

export function useApplicationQuery() {
  const [rows, setRows] = useState<ApplicationDto[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPage, setTotalPage] = useState(0);
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(20);
  const [searchInput, setSearchInput] = useState('');
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState(STATUS_ALL);
  const [reloadNonce, setReloadNonce] = useState(0);
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);

    fetchApplications({
      pageNumber: page,
      pageSize,
      appName: search || undefined,
      status: statusFilter === STATUS_ALL ? undefined : Number(statusFilter)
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
        const message = describeError(error, i18n.t('applications.loadFailed'));
        toast.error(i18n.t('applications.loadFailed'), {
          id: 'applications-load',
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
  }, [page, pageSize, reloadNonce, search, statusFilter]);

  const reload = useCallback(() => setReloadNonce((value) => value + 1), []);

  function submitSearch() {
    setPage(1);
    setSearch(searchInput.trim());
  }

  function changeStatusFilter(value: string) {
    setStatusFilter(value);
    setPage(1);
  }

  function previousPage() {
    setPage((current) => Math.max(1, current - 1));
  }

  function nextPage() {
    setPage((current) => current + 1);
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
    searchInput,
    setSearchInput,
    search,
    statusFilter,
    loading,
    failed,
    reload,
    submitSearch,
    changeStatusFilter,
    previousPage,
    nextPage,
    changePageSize
  };
}
