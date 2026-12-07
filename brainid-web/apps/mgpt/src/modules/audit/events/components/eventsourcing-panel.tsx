import { Button, Card, Skeleton } from '@brainid/share-ui';

import { CrudPage } from '../../../../components/crud-page';
import { useI18n } from '../../../../i18n';
import { fetchEventsourcingEvents, type EventsourcingEvent } from '../../../../services/audit';
import { formatDate } from '../../../../utils/date';
import type { EventsourcingPanelModel } from '../hooks/use-eventsourcing-panel';
import { EventsourcingTools } from './eventsourcing-tools';

export function EventsourcingPanel({
  projections,
  projectionsLoading,
  bootstrapping,
  bootstrap,
  ...tools
}: EventsourcingPanelModel) {
  const { t, locale } = useI18n();

  return (
    <div className="space-y-4">
      <Card className="p-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <p className="text-sm font-medium">{t('audit.eventsourcing.projections')}</p>
            <p className="text-xs text-muted-foreground">
              {t('audit.eventsourcing.projectionsDescription')}
            </p>
          </div>
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={() => void bootstrap()}
            disabled={bootstrapping}
          >
            {bootstrapping ? t('common.saving') : t('audit.eventsourcing.bootstrap')}
          </Button>
        </div>
        <div className="mt-3 space-y-2">
          {projectionsLoading ? (
            <Skeleton className="h-6 w-full" />
          ) : projections.length === 0 ? (
            <p className="text-xs text-muted-foreground">{t('common.empty')}</p>
          ) : (
            projections.map((projection) => (
              <div
                key={projection.name}
                className="flex items-center justify-between rounded-md border border-border px-3 py-2 text-xs"
              >
                <span className="font-medium">{projection.name}</span>
                <span className="text-muted-foreground">
                  position {projection.position} · lag {projection.lag}
                </span>
              </div>
            ))
          )}
        </div>
      </Card>

      <EventsourcingTools {...tools} />

      <CrudPage<EventsourcingEvent>
        embedded
        idPrefix="eventsourcing-events"
        title={t('audit.eventsourcing.eventsTitle')}
        description={t('audit.eventsourcing.eventsDescription')}
        columns={[
          {
            key: 'seq',
            label: t('audit.eventsourcing.columns.seq'),
            render: (row) => String(row.seq)
          },
          { key: 'eventType', label: t('audit.events.columns.eventType') },
          {
            key: 'aggregate',
            label: t('audit.events.columns.aggregate'),
            render: (row) => `${row.aggregateType} · ${row.aggregateId}`
          },
          {
            key: 'aggregateVersion',
            label: t('audit.eventsourcing.columns.version'),
            render: (row) => String(row.aggregateVersion)
          },
          {
            key: 'occurredDate',
            label: t('audit.events.columns.occurredDate'),
            render: (row) => formatDate(row.occurredDate, locale)
          }
        ]}
        fetchPage={(page, size) => fetchEventsourcingEvents(page, size)}
        rowKey={(row) => row.id}
      />
    </div>
  );
}
