import { EyeIcon, PlayIcon, RefreshCwIcon, ShieldCheckIcon } from 'lucide-react';

import { Button, Input } from '@brainid/share-ui';

import { CrudPage } from '../../../../components/crud-page';
import { useI18n } from '../../../../i18n';
import { fetchAuditEvents, type AuditEvent } from '../../../../services/audit';
import { formatDate } from '../../../../utils/date';
import type { EventsPanelModel } from '../hooks/use-events-panel';
import { EventDetailDialog } from './event-detail-dialog';
import { ReplayDialog } from './replay-dialog';
import { VerifyDialog } from './verify-dialog';

export function EventsPanel({
  refreshKey,
  refresh,
  eventType,
  setEventType,
  aggregate,
  setAggregate,
  verifyChain,
  verifyResult,
  closeVerify,
  detailEvent,
  detailDeliveries,
  detailLoading,
  openDetail,
  closeDetail,
  replayOpen,
  setReplayOpen,
  replayForm,
  setReplayForm,
  replaying,
  submitReplay
}: EventsPanelModel) {
  const { t, locale } = useI18n();

  return (
    <>
      <CrudPage<AuditEvent>
        embedded
        idPrefix="audit-events"
        refreshKey={refreshKey}
        title={t('audit.events.title')}
        description={t('audit.events.description')}
        toolbar={
          <>
            <Input
              className="w-40"
              placeholder={t('audit.events.filters.eventType')}
              value={eventType}
              onChange={(event) => setEventType(event.target.value)}
            />
            <Input
              className="w-40"
              placeholder={t('audit.events.filters.aggregate')}
              value={aggregate}
              onChange={(event) => setAggregate(event.target.value)}
            />
            <Button type="button" variant="outline" size="sm" onClick={refresh}>
              <RefreshCwIcon className="size-3.5" />
              {t('common.search')}
            </Button>
            <Button type="button" variant="outline" size="sm" onClick={() => void verifyChain()}>
              <ShieldCheckIcon className="size-3.5" />
              {t('audit.events.verifyChain')}
            </Button>
            <Button type="button" variant="outline" size="sm" onClick={() => setReplayOpen(true)}>
              <PlayIcon className="size-3.5" />
              {t('audit.events.replay')}
            </Button>
          </>
        }
        columns={[
          {
            key: 'occurredDate',
            label: t('audit.events.columns.occurredDate'),
            render: (row) => formatDate(row.occurredDate, locale)
          },
          { key: 'eventType', label: t('audit.events.columns.eventType') },
          {
            key: 'aggregate',
            label: t('audit.events.columns.aggregate'),
            render: (row) => `${row.aggregate} · ${row.aggregateId}`
          },
          {
            key: 'actor',
            label: t('audit.events.columns.actor'),
            render: (row) => row.actorName || row.actorId || '—'
          },
          {
            key: 'hash',
            label: t('audit.events.columns.hash'),
            render: (row) => (
              <span className="font-mono text-xs">{row.hash?.slice(0, 16) ?? '—'}</span>
            )
          }
        ]}
        fetchPage={(page, size) =>
          fetchAuditEvents(page, size, {
            eventType: eventType.trim() || undefined,
            aggregate: aggregate.trim() || undefined
          })
        }
        rowKey={(row) => row.id}
        extraRowActions={(row) => (
          <Button
            type="button"
            variant="ghost"
            size="icon-sm"
            aria-label={t('common.view')}
            onClick={() => void openDetail(row)}
          >
            <EyeIcon className="size-4" />
          </Button>
        )}
      />

      <EventDetailDialog
        event={detailEvent}
        deliveries={detailDeliveries}
        loading={detailLoading}
        onClose={closeDetail}
      />
      <ReplayDialog
        open={replayOpen}
        onOpenChange={setReplayOpen}
        form={replayForm}
        setForm={setReplayForm}
        replaying={replaying}
        onSubmit={submitReplay}
      />
      <VerifyDialog result={verifyResult} onClose={closeVerify} />
    </>
  );
}
