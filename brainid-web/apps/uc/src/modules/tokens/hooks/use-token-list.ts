import { useCallback, useEffect, useRef, useState } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import { describeError } from '../../../utils/errors';
import { totalPagesFor } from '../../../utils/pagination';
import { ucApi, type UcToken } from '../../../utils/uc-api';
import {
  TOKEN_PAGE_SIZE,
  TOKEN_SEARCH_DEBOUNCE_MS,
  emptyTokenFilters,
  type TokenFilters,
  type TokenStatusFilter
} from '../model';

export function useTokenList() {
  const { t } = useI18n();
  const [tokens, setTokens] = useState<UcToken[] | null>(null);
  const [total, setTotal] = useState(0);
  const [page, setPage] = useState(1);
  const [filters, setFilters] = useState<TokenFilters>(emptyTokenFilters);
  const [queryDraft, setQueryDraft] = useState('');
  const [loadFailed, setLoadFailed] = useState(false);
  const [loadNonce, setLoadNonce] = useState(0);
  const sequence = useRef(0);
  const current = useRef({ page, filters });

  useEffect(() => {
    current.current = { page, filters };
  }, [page, filters]);

  const load = useCallback(
    async (targetPage: number, activeFilters: TokenFilters) => {
      const requestId = sequence.current + 1;
      sequence.current = requestId;
      try {
        setLoadFailed(false);
        const result = await ucApi.tokens(
          targetPage - 1,
          TOKEN_PAGE_SIZE,
          activeFilters.q || undefined,
          activeFilters.status === 'ALL' ? undefined : activeFilters.status
        );
        if (requestId !== sequence.current) {
          return;
        }
        setTokens(result.items);
        setTotal(result.total);
      } catch (error) {
        if (requestId !== sequence.current) {
          return;
        }
        setLoadFailed(true);
        toast.error(describeError(error, t('tokens.loadFailed')), { id: 'tokens-load' });
      }
    },
    [t]
  );

  useEffect(() => {
    void load(page, filters);
  }, [load, page, filters, loadNonce]);

  useEffect(() => {
    const normalized = queryDraft.trim();
    const timer = window.setTimeout(() => {
      setPage(1);
      setFilters((prev) => (prev.q === normalized ? prev : { ...prev, q: normalized }));
    }, TOKEN_SEARCH_DEBOUNCE_MS);
    return () => window.clearTimeout(timer);
  }, [queryDraft]);

  function changeStatus(status: TokenStatusFilter) {
    setPage(1);
    setFilters((prev) => (prev.status === status ? prev : { ...prev, status }));
  }

  function clearFilters() {
    setQueryDraft('');
    setPage(1);
    setFilters((prev) => (prev.q === '' && prev.status === 'ALL' ? prev : emptyTokenFilters));
  }

  function retry() {
    setLoadNonce((value) => value + 1);
  }

  function reload() {
    return load(current.current.page, current.current.filters);
  }

  async function revoke(token: UcToken) {
    if (!token.id) {
      return;
    }
    try {
      await ucApi.revokeToken(token.id);
      toast.success(t('tokens.revoked'), { id: 'tokens-revoke' });
      const activePage = current.current.page;
      const lastPage = totalPagesFor(total, TOKEN_PAGE_SIZE);
      if (activePage > 1 && activePage === lastPage && tokens?.length === 1) {
        setPage(activePage - 1);
      } else {
        await reload();
      }
    } catch (error) {
      toast.error(describeError(error, t('tokens.revokeFailed')), { id: 'tokens-revoke' });
    }
  }

  return {
    tokens,
    page,
    filters,
    queryDraft,
    totalPages: totalPagesFor(total, TOKEN_PAGE_SIZE),
    loadFailed,
    setPage,
    setQueryDraft,
    setStatus: changeStatus,
    clearFilters,
    retry,
    reload,
    revoke
  };
}
