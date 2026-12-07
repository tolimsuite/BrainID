import { useCallback, useEffect, useState } from 'react';

import { toast } from '@brainid/share-ui';

import { i18n } from '../../../../i18n';
import { fetchMigrationJobs, type MigrationJobView } from '../../../../services/migrations';
import { describeError } from '../../../../utils/errors';

export function useMigrationJobs() {
  const [rows, setRows] = useState<MigrationJobView[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPage, setTotalPage] = useState(0);
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(20);
  const [reloadNonce, setReloadNonce] = useState(0);
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);

    fetchMigrationJobs(page, pageSize)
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
        const message = describeError(error, i18n.t('migrations.loadFailed'));
        toast.error(i18n.t('migrations.loadFailed'), {
          id: 'migrations-load',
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

  const reload = useCallback(() => setReloadNonce((value) => value + 1), []);

  function changePageSize(size: number) {
    setPageSize(size);
    setPage(1);
  }

  function goToPreviousPage() {
    setPage((current) => Math.max(1, current - 1));
  }

  function goToNextPage() {
    setPage((current) => current + 1);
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
    goToNextPage
  };
}
