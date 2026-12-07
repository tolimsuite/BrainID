import { useCallback, useEffect, useRef, useState } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import { describeError } from '../../../utils/errors';
import { ucApi, type PrivacyRequestPage, type PrivacyRequestType } from '../../../utils/uc-api';
import {
  PRIVACY_PAGE_SIZE,
  emptyPrivacyFilters,
  type PrivacyFilters,
  type PrivacyStatusFilter,
  type PrivacyTypeFilter
} from '../model';

export function usePrivacyRequests() {
  const { t } = useI18n();
  const [page, setPage] = useState(1);
  const [filters, setFilters] = useState<PrivacyFilters>(emptyPrivacyFilters);
  const [data, setData] = useState<PrivacyRequestPage | null>(null);
  const [loadFailed, setLoadFailed] = useState(false);
  const [loadNonce, setLoadNonce] = useState(0);
  const [creating, setCreating] = useState<PrivacyRequestType | null>(null);
  const sequence = useRef(0);
  const current = useRef({ page, filters });

  useEffect(() => {
    current.current = { page, filters };
  }, [page, filters]);

  const load = useCallback(
    async (targetPage: number, activeFilters: PrivacyFilters) => {
      const requestId = sequence.current + 1;
      sequence.current = requestId;
      try {
        setLoadFailed(false);
        const result = await ucApi.privacyRequests(
          targetPage,
          PRIVACY_PAGE_SIZE,
          activeFilters.type === 'ALL' ? undefined : activeFilters.type,
          activeFilters.status === 'ALL' ? undefined : activeFilters.status
        );
        if (requestId !== sequence.current) {
          return;
        }
        if (result.rows.length === 0 && targetPage > 1) {
          setPage(targetPage - 1);
          return;
        }
        setData(result);
      } catch (error) {
        if (requestId !== sequence.current) {
          return;
        }
        setLoadFailed(true);
        toast.error(describeError(error, t('privacy.loadFailed')), { id: 'privacy-load' });
      }
    },
    [t]
  );

  useEffect(() => {
    void load(page, filters);
  }, [load, page, filters, loadNonce]);

  function changeType(type: PrivacyTypeFilter) {
    setPage(1);
    setFilters((prev) => (prev.type === type ? prev : { ...prev, type }));
  }

  function changeStatus(status: PrivacyStatusFilter) {
    setPage(1);
    setFilters((prev) => (prev.status === status ? prev : { ...prev, status }));
  }

  function clearFilters() {
    setPage(1);
    setFilters((prev) =>
      prev.type === 'ALL' && prev.status === 'ALL' ? prev : emptyPrivacyFilters
    );
  }

  async function createRequest(type: PrivacyRequestType) {
    if (creating) {
      return;
    }
    setCreating(type);
    try {
      await ucApi.createPrivacyRequest(type, type === 'DELETE');
      toast.success(t('privacy.requested'), { id: 'privacy-request' });
      await load(current.current.page, current.current.filters);
    } catch (error) {
      toast.error(describeError(error, t('privacy.requestFailed')), { id: 'privacy-request' });
    } finally {
      setCreating(null);
    }
  }

  function retry() {
    setLoadNonce((value) => value + 1);
  }

  return {
    page,
    filters,
    data,
    loadFailed,
    creating,
    setPage,
    setType: changeType,
    setStatus: changeStatus,
    clearFilters,
    createRequest,
    retry
  };
}
