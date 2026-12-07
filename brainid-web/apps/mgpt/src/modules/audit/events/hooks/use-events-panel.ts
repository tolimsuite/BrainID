import { useState, type Dispatch, type FormEvent, type SetStateAction } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import {
  fetchAuditEvent,
  fetchEventDeliveries,
  replayEvents,
  verifyEventChain,
  type AuditEvent,
  type EventDelivery
} from '../../../../services/audit';
import { describeError } from '../../../../utils/errors';
import { emptyReplayForm, type ReplayFormState } from '../model';

export interface EventsPanelModel {
  refreshKey: number;
  refresh: () => void;
  eventType: string;
  setEventType: (value: string) => void;
  aggregate: string;
  setAggregate: (value: string) => void;
  verifyChain: () => Promise<void>;
  verifyResult: unknown;
  closeVerify: () => void;
  detailEvent: AuditEvent | null;
  detailDeliveries: EventDelivery[];
  detailLoading: boolean;
  openDetail: (event: AuditEvent) => Promise<void>;
  closeDetail: () => void;
  replayOpen: boolean;
  setReplayOpen: (open: boolean) => void;
  replayForm: ReplayFormState;
  setReplayForm: Dispatch<SetStateAction<ReplayFormState>>;
  replaying: boolean;
  submitReplay: (event: FormEvent<HTMLFormElement>) => Promise<void>;
}

export function useEventsPanel(): EventsPanelModel {
  const { t } = useI18n();
  const [refreshKey, setRefreshKey] = useState(0);
  const [eventType, setEventType] = useState('');
  const [aggregate, setAggregate] = useState('');
  const [detailEvent, setDetailEvent] = useState<AuditEvent | null>(null);
  const [detailDeliveries, setDetailDeliveries] = useState<EventDelivery[]>([]);
  const [detailLoading, setDetailLoading] = useState(false);
  const [verifyResult, setVerifyResult] = useState<unknown>(null);
  const [replayOpen, setReplayOpen] = useState(false);
  const [replayForm, setReplayForm] = useState<ReplayFormState>(emptyReplayForm);
  const [replaying, setReplaying] = useState(false);

  async function openDetail(event: AuditEvent) {
    setDetailEvent(event);
    setDetailLoading(true);
    try {
      const [full, deliveries] = await Promise.all([
        fetchAuditEvent(event.id).catch(() => event),
        fetchEventDeliveries(event.id).catch(() => ({ rows: [] as EventDelivery[] }))
      ]);
      setDetailEvent(full);
      setDetailDeliveries(deliveries.rows);
    } finally {
      setDetailLoading(false);
    }
  }

  async function verifyChain() {
    try {
      setVerifyResult(await verifyEventChain());
      toast.success(t('audit.events.verified'), { id: 'audit-verify' });
    } catch (error) {
      toast.error(describeError(error, t('common.loadFailed')), { id: 'audit-verify' });
    }
  }

  async function submitReplay(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (replaying) {
      return;
    }
    setReplaying(true);
    try {
      const result = await replayEvents({
        eventIds: replayForm.eventIds
          .split(',')
          .map((id) => id.trim())
          .filter(Boolean),
        from: replayForm.from ? new Date(replayForm.from).toISOString() : undefined,
        to: replayForm.to ? new Date(replayForm.to).toISOString() : undefined,
        eventType: replayForm.eventType.trim() || undefined
      });
      toast.success(t('audit.events.replayed', { count: result.enqueued }), {
        id: 'audit-replay'
      });
      setReplayOpen(false);
    } catch (error) {
      toast.error(describeError(error, t('common.saveFailed')), { id: 'audit-replay' });
    } finally {
      setReplaying(false);
    }
  }

  return {
    refreshKey,
    refresh: () => setRefreshKey((value) => value + 1),
    eventType,
    setEventType,
    aggregate,
    setAggregate,
    verifyChain,
    verifyResult,
    closeVerify: () => setVerifyResult(null),
    detailEvent,
    detailDeliveries,
    detailLoading,
    openDetail,
    closeDetail: () => setDetailEvent(null),
    replayOpen,
    setReplayOpen,
    replayForm,
    setReplayForm,
    replaying,
    submitReplay
  };
}
