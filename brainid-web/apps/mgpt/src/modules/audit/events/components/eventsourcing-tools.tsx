import { Button, Card, Checkbox, Field, FieldLabel, Input, Textarea } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { EventsourcingToolsModel } from '../hooks/use-eventsourcing-panel';

export function EventsourcingTools({
  projectionForm,
  setProjectionForm,
  rebuildForm,
  setRebuildForm,
  aggregateJson,
  toolsBusy,
  runProjectionReplay,
  runAggregateRebuild,
  loadAggregate
}: EventsourcingToolsModel) {
  const { t } = useI18n();

  return (
    <Card className="p-4">
      <p className="text-sm font-medium">{t('audit.eventsourcing.tools')}</p>
      <div className="mt-3 grid gap-4 lg:grid-cols-2">
        <form onSubmit={runProjectionReplay} className="space-y-3">
          <p className="text-xs font-medium">{t('audit.eventsourcing.replayTitle')}</p>
          <Field>
            <FieldLabel htmlFor="projection-name">{t('audit.eventsourcing.projector')}</FieldLabel>
            <Input
              id="projection-name"
              value={projectionForm.projector}
              onChange={(event) =>
                setProjectionForm((current) => ({
                  ...current,
                  projector: event.target.value
                }))
              }
              required
            />
          </Field>
          <div className="grid grid-cols-2 gap-3">
            <Field>
              <FieldLabel htmlFor="projection-from">
                {t('audit.eventsourcing.fromPosition')}
              </FieldLabel>
              <Input
                id="projection-from"
                type="number"
                value={projectionForm.fromPosition}
                onChange={(event) =>
                  setProjectionForm((current) => ({
                    ...current,
                    fromPosition: event.target.value
                  }))
                }
              />
            </Field>
            <Field>
              <FieldLabel htmlFor="projection-max">{t('audit.eventsourcing.maxEvents')}</FieldLabel>
              <Input
                id="projection-max"
                type="number"
                value={projectionForm.maxEvents}
                onChange={(event) =>
                  setProjectionForm((current) => ({
                    ...current,
                    maxEvents: event.target.value
                  }))
                }
              />
            </Field>
          </div>
          <Field orientation="horizontal" className="items-center">
            <Checkbox
              id="projection-dry-run"
              checked={projectionForm.dryRun}
              onCheckedChange={(checked) =>
                setProjectionForm((current) => ({ ...current, dryRun: checked === true }))
              }
            />
            <FieldLabel htmlFor="projection-dry-run">{t('audit.eventsourcing.dryRun')}</FieldLabel>
          </Field>
          <Button type="submit" size="sm" disabled={toolsBusy}>
            {toolsBusy ? t('common.saving') : t('audit.eventsourcing.replay')}
          </Button>
        </form>

        <form onSubmit={runAggregateRebuild} className="space-y-3">
          <p className="text-xs font-medium">{t('audit.eventsourcing.rebuildTitle')}</p>
          <div className="grid grid-cols-2 gap-3">
            <Field>
              <FieldLabel htmlFor="aggregate-type">
                {t('audit.eventsourcing.aggregateType')}
              </FieldLabel>
              <Input
                id="aggregate-type"
                value={rebuildForm.aggregateType}
                onChange={(event) =>
                  setRebuildForm((current) => ({
                    ...current,
                    aggregateType: event.target.value
                  }))
                }
                required
              />
            </Field>
            <Field>
              <FieldLabel htmlFor="aggregate-id">{t('audit.eventsourcing.aggregateId')}</FieldLabel>
              <Input
                id="aggregate-id"
                value={rebuildForm.aggregateId}
                onChange={(event) =>
                  setRebuildForm((current) => ({
                    ...current,
                    aggregateId: event.target.value
                  }))
                }
                required
              />
            </Field>
          </div>
          <Field>
            <FieldLabel htmlFor="aggregate-projector">
              {t('audit.eventsourcing.projector')}
            </FieldLabel>
            <Input
              id="aggregate-projector"
              value={rebuildForm.projector}
              onChange={(event) =>
                setRebuildForm((current) => ({
                  ...current,
                  projector: event.target.value
                }))
              }
              required
            />
          </Field>
          <Field orientation="horizontal" className="items-center">
            <Checkbox
              id="aggregate-dry-run"
              checked={rebuildForm.dryRun}
              onCheckedChange={(checked) =>
                setRebuildForm((current) => ({ ...current, dryRun: checked === true }))
              }
            />
            <FieldLabel htmlFor="aggregate-dry-run">{t('audit.eventsourcing.dryRun')}</FieldLabel>
          </Field>
          <div className="flex gap-2">
            <Button type="submit" size="sm" disabled={toolsBusy}>
              {toolsBusy ? t('common.saving') : t('audit.eventsourcing.rebuild')}
            </Button>
            <Button type="button" variant="outline" size="sm" onClick={() => void loadAggregate()}>
              {t('audit.eventsourcing.loadAggregate')}
            </Button>
          </div>
        </form>
      </div>
      {aggregateJson ? (
        <Textarea readOnly rows={12} className="mt-3 font-mono text-xs" value={aggregateJson} />
      ) : null}
    </Card>
  );
}
