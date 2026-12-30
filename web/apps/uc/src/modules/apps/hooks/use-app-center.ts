import type { AppGroupListResult } from '@brainid/api-client';
import { useCallback, useEffect, useState } from 'react';

import { APP_PAGE_SIZE } from '../model';
import type { AppLoginState, UcAppListItem } from '../model';
import { fetchAppGroups, fetchAppList } from '../requests';

export interface AppCenterState {
  items: UcAppListItem[];
  groups: AppGroupListResult[];
  total: number;
  page: number;
  pageSize: number;
  name: string;
  groupId: string;
  loginState: AppLoginState;
  loading: boolean;
  failed: boolean;
  submitSearch: (value: string) => void;
  changeGroup: (value: string) => void;
  changeLoginState: (value: AppLoginState) => void;
  changePage: (page: number) => void;
  refresh: () => void;
}

export function useAppCenter(): AppCenterState {
  const [items, setItems] = useState<UcAppListItem[]>([]);
  const [groups, setGroups] = useState<AppGroupListResult[]>([]);
  const [total, setTotal] = useState(0);
  const [page, setPage] = useState(1);
  const [name, setName] = useState('');
  const [groupId, setGroupId] = useState('');
  const [loginState, setLoginState] = useState<AppLoginState>('all');
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    let active = true;
    void fetchAppGroups()
      .then((result) => {
        if (active) {
          setGroups(result);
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
  }, []);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);
    void fetchAppList({
      name: name || undefined,
      groupId: groupId || undefined,
      loginState,
      current: page,
      pageSize: APP_PAGE_SIZE
    })
      .then((result) => {
        if (!active) {
          return;
        }
        setItems(result.items);
        setTotal(result.total);
      })
      .catch(() => {
        if (active) {
          setItems([]);
          setTotal(0);
          setFailed(true);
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
  }, [groupId, loginState, name, page, reloadKey]);

  const submitSearch = useCallback((value: string) => {
    setName(value.trim());
    setPage(1);
  }, []);

  const changeGroup = useCallback((value: string) => {
    setGroupId(value);
    setPage(1);
  }, []);

  const changeLoginState = useCallback((value: AppLoginState) => {
    setLoginState(value);
    setPage(1);
  }, []);

  const changePage = useCallback((nextPage: number) => {
    setPage(nextPage);
  }, []);

  const refresh = useCallback(() => {
    setReloadKey((current) => current + 1);
  }, []);

  return {
    items,
    groups,
    total,
    page,
    pageSize: APP_PAGE_SIZE,
    name,
    groupId,
    loginState,
    loading,
    failed,
    submitSearch,
    changeGroup,
    changeLoginState,
    changePage,
    refresh
  };
}
