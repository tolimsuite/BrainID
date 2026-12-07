import { useCallback, useEffect, useMemo, useState } from 'react';

import type { ApplicationDto, ResourceView } from '@brainid/api-client';
import { toast } from '@brainid/share-ui';

import { i18n } from '../../../../i18n';
import { fetchApplications } from '../../../../services/applications';
import { fetchResources } from '../../../../services/resources';
import { describeError } from '../../../../utils/errors';
import { TYPE_ALL } from '../model';

export function usePermissionQuery() {
  const [apps, setApps] = useState<ApplicationDto[]>([]);
  const [appId, setAppId] = useState('');
  const [rows, setRows] = useState<ResourceView[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPage, setTotalPage] = useState(0);
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(20);
  const [searchInput, setSearchInput] = useState('');
  const [search, setSearch] = useState('');
  const [typeFilter, setTypeFilter] = useState(TYPE_ALL);
  const [reloadNonce, setReloadNonce] = useState(0);
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    let active = true;
    fetchApplications({ pageNumber: 1, pageSize: 100 })
      .then((result) => {
        if (active) {
          const nextApps = result.rows ?? [];
          setApps(nextApps);
          setAppId((current) => current || nextApps[0]?.id || '');
        }
      })
      .catch(() => {
        if (active) {
          setApps([]);
        }
      });
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    let active = true;

    if (!appId) {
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

    fetchResources({
      appId,
      pageNumber: page,
      pageSize,
      resourceName: search || undefined,
      resourceType: typeFilter === TYPE_ALL ? undefined : typeFilter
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
        const message = describeError(error, i18n.t('permissions.loadFailed'));
        toast.error(i18n.t('permissions.loadFailed'), {
          id: 'permissions-load',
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
  }, [appId, page, pageSize, reloadNonce, search, typeFilter]);

  const appItems = useMemo(
    () =>
      apps.map((application) => ({
        value: application.id,
        label: application.appName
      })),
    [apps]
  );

  const selectedApp = apps.find((application) => application.id === appId);

  const reload = useCallback(() => setReloadNonce((value) => value + 1), []);

  function submitSearch() {
    setPage(1);
    setSearch(searchInput.trim());
  }

  function changeAppId(value: string) {
    setAppId(value);
    setPage(1);
  }

  function changeTypeFilter(value: string) {
    setTypeFilter(value);
    setPage(1);
  }

  function changePageSize(size: number) {
    setPageSize(size);
    setPage(1);
  }

  function previousPage() {
    setPage((current) => Math.max(1, current - 1));
  }

  function nextPage() {
    setPage((current) => current + 1);
  }

  return {
    appId,
    appItems,
    selectedApp,
    rows,
    total,
    totalPage,
    page,
    pageSize,
    setPage,
    searchInput,
    setSearchInput,
    search,
    typeFilter,
    loading,
    failed,
    reload,
    submitSearch,
    changeAppId,
    changeTypeFilter,
    changePageSize,
    previousPage,
    nextPage
  };
}
