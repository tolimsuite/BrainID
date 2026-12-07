import { useEffect, useState, type FormEvent } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import {
  createMapping,
  deleteCheckpoint,
  deleteMapping,
  fetchCdcStatus,
  fetchCheckpoints,
  fetchMappings,
  fetchSynchronizerOptions,
  fetchWebhookTokenState,
  rotateWebhookToken,
  updateMapping,
  type CdcStatus,
  type SyncCheckpoint,
  type SyncMapping,
  type SynchronizerOption,
  type WebhookTokenState
} from '../../../../services/sync-admin';
import { describeError } from '../../../../utils/errors';
import { EMPTY_MAPPING } from '../model';

export function useSyncAdmin() {
  const { t } = useI18n();
  const [synchronizers, setSynchronizers] = useState<SynchronizerOption[]>([]);
  const [syncId, setSyncId] = useState('');
  const [mappings, setMappings] = useState<SyncMapping[]>([]);
  const [mappingsLoading, setMappingsLoading] = useState(false);
  const [mappingDraft, setMappingDraft] = useState<SyncMapping | null>(null);
  const [savingMapping, setSavingMapping] = useState(false);
  const [checkpoints, setCheckpoints] = useState<SyncCheckpoint[]>([]);
  const [checkpointsLoading, setCheckpointsLoading] = useState(false);
  const [tokenState, setTokenState] = useState<WebhookTokenState | null>(null);
  const [rotatedToken, setRotatedToken] = useState('');
  const [cdc, setCdc] = useState<CdcStatus | null>(null);
  const [refreshKey, setRefreshKey] = useState(0);

  useEffect(() => {
    fetchSynchronizerOptions()
      .then((rows) => {
        setSynchronizers(rows);
        setSyncId((current) => current || rows[0]?.id || '');
      })
      .catch((error) =>
        toast.error(describeError(error, t('common.loadFailed')), {
          id: 'sync-admin-options'
        })
      );
    fetchCdcStatus()
      .then(setCdc)
      .catch(() => undefined);
  }, [t]);

  useEffect(() => {
    if (!syncId) {
      return;
    }
    setMappingsLoading(true);
    fetchMappings(syncId)
      .then((rows) => setMappings(Array.isArray(rows) ? rows : []))
      .catch((error) =>
        toast.error(describeError(error, t('common.loadFailed')), {
          id: 'sync-mappings-load'
        })
      )
      .finally(() => setMappingsLoading(false));

    setCheckpointsLoading(true);
    fetchCheckpoints(syncId)
      .then(setCheckpoints)
      .catch(() => setCheckpoints([]))
      .finally(() => setCheckpointsLoading(false));

    fetchWebhookTokenState(syncId)
      .then(setTokenState)
      .catch(() => setTokenState(null));
  }, [syncId, refreshKey]);

  async function submitMapping(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!mappingDraft || savingMapping) {
      return;
    }
    setSavingMapping(true);
    try {
      if (mappingDraft.id) {
        await updateMapping({ ...mappingDraft, syncId: Number(syncId) });
      } else {
        await createMapping({ ...mappingDraft, syncId: Number(syncId) });
      }
      toast.success(mappingDraft.id ? t('common.updated') : t('common.created'), {
        id: 'sync-mapping-save'
      });
      setMappingDraft(null);
      setRefreshKey((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('common.saveFailed')), {
        id: 'sync-mapping-save'
      });
    } finally {
      setSavingMapping(false);
    }
  }

  async function removeMapping(row: SyncMapping) {
    if (!row.id) {
      return;
    }
    try {
      await deleteMapping(row.id);
      toast.success(t('common.deleted'), { id: 'sync-mapping-delete' });
      setRefreshKey((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('common.deleteFailed')), {
        id: 'sync-mapping-delete'
      });
    }
  }

  async function removeCheckpoint(row: SyncCheckpoint) {
    try {
      await deleteCheckpoint(syncId, row.resource);
      toast.success(t('common.deleted'), { id: 'sync-checkpoint-delete' });
      setRefreshKey((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('common.deleteFailed')), {
        id: 'sync-checkpoint-delete'
      });
    }
  }

  async function rotateToken() {
    try {
      const result = await rotateWebhookToken(syncId);
      setRotatedToken(result.token);
      setRefreshKey((value) => value + 1);
      toast.success(t('syncAdmin.webhook.rotated'), { id: 'sync-webhook-rotate' });
    } catch (error) {
      toast.error(describeError(error, t('common.saveFailed')), {
        id: 'sync-webhook-rotate'
      });
    }
  }

  function openCreateMapping() {
    setMappingDraft({ ...EMPTY_MAPPING });
  }

  function editMapping(row: SyncMapping) {
    setMappingDraft(row);
  }

  function closeMapping() {
    setMappingDraft(null);
  }

  function updateMappingDraft(patch: Partial<SyncMapping>) {
    setMappingDraft((current) => (current ? { ...current, ...patch } : current));
  }

  return {
    synchronizers,
    syncId,
    setSyncId,
    mappings,
    mappingsLoading,
    mappingDraft,
    savingMapping,
    submitMapping,
    openCreateMapping,
    editMapping,
    closeMapping,
    updateMappingDraft,
    removeMapping,
    checkpoints,
    checkpointsLoading,
    removeCheckpoint,
    tokenState,
    rotatedToken,
    rotateToken,
    cdc
  };
}

export type SyncAdminState = ReturnType<typeof useSyncAdmin>;
