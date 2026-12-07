import { useCallback, useEffect, useRef, useState } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import { describeError } from '../../../utils/errors';
import { ucApi, type TrustedDevice, type TrustedDevicePage } from '../../../utils/uc-api';
import {
  DEVICES_PAGE_SIZE,
  DEVICE_SEARCH_DEBOUNCE_MS,
  emptyDeviceFilters,
  type DeviceFilters,
  type DeviceStateFilter
} from '../model';

export function useTrustedDevices() {
  const { t } = useI18n();
  const [page, setPage] = useState(1);
  const [filters, setFilters] = useState<DeviceFilters>(emptyDeviceFilters);
  const [queryDraft, setQueryDraft] = useState('');
  const [data, setData] = useState<TrustedDevicePage | null>(null);
  const [loadFailed, setLoadFailed] = useState(false);
  const [loadNonce, setLoadNonce] = useState(0);
  const [revoking, setRevoking] = useState<TrustedDevice | null>(null);
  const [revokingAll, setRevokingAll] = useState(false);
  const sequence = useRef(0);
  const current = useRef({ page, filters });

  useEffect(() => {
    current.current = { page, filters };
  }, [page, filters]);

  const load = useCallback(
    async (targetPage: number, activeFilters: DeviceFilters) => {
      const requestId = sequence.current + 1;
      sequence.current = requestId;
      try {
        setLoadFailed(false);
        const result = await ucApi.devices(
          targetPage,
          DEVICES_PAGE_SIZE,
          activeFilters.q || undefined,
          activeFilters.state === 'ALL' ? undefined : activeFilters.state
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
        toast.error(describeError(error, t('devices.loadFailed')), { id: 'devices-load' });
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
    }, DEVICE_SEARCH_DEBOUNCE_MS);
    return () => window.clearTimeout(timer);
  }, [queryDraft]);

  function changeState(state: DeviceStateFilter) {
    setPage(1);
    setFilters((prev) => (prev.state === state ? prev : { ...prev, state }));
  }

  function clearFilters() {
    setQueryDraft('');
    setPage(1);
    setFilters((prev) => (prev.q === '' && prev.state === 'ALL' ? prev : emptyDeviceFilters));
  }

  async function revoke(device: TrustedDevice) {
    setRevoking(null);
    if (!device.id) {
      return;
    }
    try {
      await ucApi.revokeDevice(device.id);
      toast.success(t('devices.revoked'), { id: 'devices-revoke' });
      await load(current.current.page, current.current.filters);
    } catch (error) {
      toast.error(describeError(error, t('devices.revokeFailed')), { id: 'devices-revoke' });
    }
  }

  async function revokeAll(): Promise<boolean> {
    if (revokingAll) {
      return false;
    }
    setRevokingAll(true);
    try {
      await ucApi.revokeAllDevices();
      toast.success(t('devices.revokeAllDone'), { id: 'devices-revoke-all' });
      return true;
    } catch (error) {
      toast.error(describeError(error, t('devices.revokeAllFailed')), {
        id: 'devices-revoke-all'
      });
      return false;
    } finally {
      setRevokingAll(false);
    }
  }

  function retry() {
    setLoadNonce((value) => value + 1);
  }

  return {
    page,
    filters,
    queryDraft,
    data,
    loadFailed,
    revoking,
    revokingAll,
    setPage,
    setQueryDraft,
    setState: changeState,
    clearFilters,
    setRevoking,
    revoke,
    revokeAll,
    retry
  };
}
