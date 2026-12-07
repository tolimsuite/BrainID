import { useEffect, useMemo, useState, type FormEvent } from 'react';

import type { HistoryLoginView } from '@brainid/api-client';
import { toast } from '@brainid/share-ui';

import { i18n, useI18n } from '../../../../i18n';
import { fetchSessions, terminateSessions } from '../../../../services/sessions';
import { describeError } from '../../../../utils/errors';
import { LOGIN_TYPE_ALL, LOGIN_TYPE_OPTIONS } from '../model';

export function useSessions() {
  const { t } = useI18n();

  const [rows, setRows] = useState<HistoryLoginView[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPage, setTotalPage] = useState(0);
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(20);
  const [searchInput, setSearchInput] = useState('');
  const [search, setSearch] = useState('');
  const [loginTypeFilter, setLoginTypeFilter] = useState(LOGIN_TYPE_ALL);
  const [reloadNonce, setReloadNonce] = useState(0);
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);
  const [terminateTarget, setTerminateTarget] = useState<HistoryLoginView | null>(null);
  const [terminating, setTerminating] = useState(false);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);

    fetchSessions({
      pageNumber: page,
      pageSize,
      username: search || undefined,
      loginType: loginTypeFilter === LOGIN_TYPE_ALL ? undefined : loginTypeFilter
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
        const message = describeError(error, i18n.t('sessions.loadFailed'));
        toast.error(i18n.t('sessions.loadFailed'), {
          id: 'sessions-load',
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
  }, [loginTypeFilter, page, pageSize, reloadNonce, search]);

  const loginTypeItems = useMemo(
    () => [
      { value: LOGIN_TYPE_ALL, label: t('sessions.loginTypes.all') },
      ...LOGIN_TYPE_OPTIONS.map((item) => ({ value: item.value, label: t(item.labelKey) }))
    ],
    [t]
  );

  function reload() {
    setReloadNonce((value) => value + 1);
  }

  function submitSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setPage(1);
    setSearch(searchInput.trim());
  }

  function changeLoginType(value: string) {
    setLoginTypeFilter(value);
    setPage(1);
  }

  function changePageSize(value: string) {
    setPageSize(Number(value));
    setPage(1);
  }

  function goToPreviousPage() {
    setPage((current) => Math.max(1, current - 1));
  }

  function goToNextPage() {
    setPage((current) => current + 1);
  }

  function requestTerminate(session: HistoryLoginView) {
    setTerminateTarget(session);
  }

  function closeTerminate() {
    if (!terminating) {
      setTerminateTarget(null);
    }
  }

  async function confirmTerminate() {
    const sessionId = terminateTarget?.sessionId ?? terminateTarget?.id;
    if (!sessionId || terminating) {
      return;
    }
    setTerminating(true);
    try {
      await terminateSessions(sessionId);
      toast.success(t('sessions.terminated'), { id: 'session-terminate' });
      setTerminateTarget(null);
      if (rows.length === 1 && page > 1) {
        setPage((current) => current - 1);
      } else {
        reload();
      }
    } catch (error) {
      toast.error(describeError(error, t('sessions.terminateFailed')), {
        id: 'session-terminate'
      });
    } finally {
      setTerminating(false);
    }
  }

  return {
    rows,
    total,
    totalPage,
    page,
    pageSize,
    searchInput,
    loginTypeFilter,
    loading,
    failed,
    terminateTarget,
    terminating,
    loginTypeItems,
    setSearchInput,
    changeLoginType,
    changePageSize,
    goToPreviousPage,
    goToNextPage,
    reload,
    submitSearch,
    requestTerminate,
    closeTerminate,
    confirmTerminate
  };
}
