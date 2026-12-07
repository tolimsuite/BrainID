import { useCallback, useEffect, useState } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { fetchAppsInAccess, type AccessSubjectType } from '../../../../services/access-control';
import { describeError } from '../../../../utils/errors';
import type { AccessRow } from '../model';

type UseAccessQueryOptions = {
  subjectType: AccessSubjectType;
  subjectId: string;
  includeDescendants: boolean;
};

export function useAccessQuery({
  subjectType,
  subjectId,
  includeDescendants
}: UseAccessQueryOptions) {
  const { t } = useI18n();
  const [rows, setRows] = useState<AccessRow[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPage, setTotalPage] = useState(0);
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(10);
  const [search, setSearch] = useState('');
  const [searchInput, setSearchInput] = useState('');
  const [loading, setLoading] = useState(false);
  const [reloadNonce, setReloadNonce] = useState(0);

  useEffect(() => {
    if (!subjectId) {
      setRows([]);
      setTotal(0);
      setTotalPage(0);
      return;
    }
    let active = true;
    setLoading(true);
    fetchAppsInAccess({
      subjectType,
      subjectId,
      includeDescendants: subjectType === 'ORG' ? includeDescendants : undefined,
      appName: search || undefined,
      pageNumber: page,
      pageSize
    })
      .then((result) => {
        if (!active) {
          return;
        }
        setRows((result.rows ?? []) as AccessRow[]);
        setTotal(result.total ?? 0);
        setTotalPage(result.totalPage ?? 0);
      })
      .catch((error) => {
        if (active) {
          toast.error(describeError(error, t('accessControl.loadFailed')), {
            id: 'access-load'
          });
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [subjectId, subjectType, includeDescendants, page, pageSize, search, reloadNonce, t]);

  const reload = useCallback(() => setReloadNonce((value) => value + 1), []);

  function submitSearch() {
    setPage(1);
    setSearch(searchInput.trim());
  }

  function resetPage() {
    setPage(1);
  }

  function changePageSize(size: number) {
    setPageSize(size);
    setPage(1);
  }

  function previousPage() {
    setPage((value) => Math.max(1, value - 1));
  }

  function nextPage() {
    setPage((value) => value + 1);
  }

  return {
    rows,
    total,
    totalPage,
    page,
    pageSize,
    search,
    searchInput,
    setSearchInput,
    loading,
    reload,
    submitSearch,
    resetPage,
    changePageSize,
    previousPage,
    nextPage
  };
}
