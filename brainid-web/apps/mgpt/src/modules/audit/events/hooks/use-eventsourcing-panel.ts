import { useEffect, useState, type Dispatch, type FormEvent, type SetStateAction } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import {
  bootstrapEventStore,
  fetchAggregateEvents,
  fetchAggregateState,
  fetchProjections,
  rebuildAggregate,
  replayProjection,
  type ProjectionStatus
} from '../../../../services/audit';
import { describeError } from '../../../../utils/errors';
import {
  emptyProjectionForm,
  emptyRebuildForm,
  type ProjectionFormState,
  type RebuildFormState
} from '../model';

export interface EventsourcingToolsModel {
  projectionForm: ProjectionFormState;
  setProjectionForm: Dispatch<SetStateAction<ProjectionFormState>>;
  rebuildForm: RebuildFormState;
  setRebuildForm: Dispatch<SetStateAction<RebuildFormState>>;
  aggregateJson: string;
  toolsBusy: boolean;
  runProjectionReplay: (event: FormEvent<HTMLFormElement>) => Promise<void>;
  runAggregateRebuild: (event: FormEvent<HTMLFormElement>) => Promise<void>;
  loadAggregate: () => Promise<void>;
}

export interface EventsourcingPanelModel extends EventsourcingToolsModel {
  projections: ProjectionStatus[];
  projectionsLoading: boolean;
  bootstrapping: boolean;
  bootstrap: () => Promise<void>;
}

export function useEventsourcingPanel(): EventsourcingPanelModel {
  const { t } = useI18n();
  const [projections, setProjections] = useState<ProjectionStatus[]>([]);
  const [projectionsLoading, setProjectionsLoading] = useState(true);
  const [bootstrapping, setBootstrapping] = useState(false);
  const [projectionForm, setProjectionForm] = useState<ProjectionFormState>(emptyProjectionForm);
  const [rebuildForm, setRebuildForm] = useState<RebuildFormState>(emptyRebuildForm);
  const [aggregateJson, setAggregateJson] = useState('');
  const [toolsBusy, setToolsBusy] = useState(false);

  useEffect(() => {
    let active = true;
    fetchProjections()
      .then((rows) => {
        if (active) {
          setProjections(rows);
        }
      })
      .catch(() => undefined)
      .finally(() => {
        if (active) {
          setProjectionsLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, []);

  async function runProjectionReplay(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (toolsBusy) {
      return;
    }
    setToolsBusy(true);
    try {
      const result = await replayProjection(projectionForm.projector.trim(), {
        fromPosition: projectionForm.fromPosition ? Number(projectionForm.fromPosition) : undefined,
        maxEvents: projectionForm.maxEvents ? Number(projectionForm.maxEvents) : undefined,
        dryRun: projectionForm.dryRun
      });
      toast.success(t('audit.eventsourcing.replayDone'), { id: 'projection-replay' });
      setAggregateJson(JSON.stringify(result, null, 2) ?? '');
    } catch (error) {
      toast.error(describeError(error, t('common.saveFailed')), {
        id: 'projection-replay'
      });
    } finally {
      setToolsBusy(false);
    }
  }

  async function runAggregateRebuild(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (toolsBusy) {
      return;
    }
    setToolsBusy(true);
    try {
      const result = await rebuildAggregate(
        rebuildForm.aggregateType.trim(),
        rebuildForm.aggregateId.trim(),
        { projector: rebuildForm.projector.trim(), dryRun: rebuildForm.dryRun }
      );
      toast.success(t('audit.eventsourcing.rebuildDone'), { id: 'aggregate-rebuild' });
      setAggregateJson(JSON.stringify(result, null, 2) ?? '');
    } catch (error) {
      toast.error(describeError(error, t('common.saveFailed')), {
        id: 'aggregate-rebuild'
      });
    } finally {
      setToolsBusy(false);
    }
  }

  async function loadAggregate() {
    if (toolsBusy) {
      return;
    }
    setToolsBusy(true);
    try {
      const [eventsData, stateData] = await Promise.all([
        fetchAggregateEvents(rebuildForm.aggregateType.trim(), rebuildForm.aggregateId.trim()),
        fetchAggregateState(rebuildForm.aggregateType.trim(), rebuildForm.aggregateId.trim())
      ]);
      setAggregateJson(JSON.stringify({ events: eventsData, state: stateData }, null, 2) ?? '');
    } catch (error) {
      toast.error(describeError(error, t('common.loadFailed')), {
        id: 'aggregate-load'
      });
    } finally {
      setToolsBusy(false);
    }
  }

  async function bootstrap() {
    if (bootstrapping) {
      return;
    }
    setBootstrapping(true);
    try {
      const result = await bootstrapEventStore();
      toast.success(
        t('audit.eventsourcing.bootstrapDone', {
          users: result.users,
          organizations: result.organizations
        }),
        { id: 'audit-bootstrap' }
      );
    } catch (error) {
      toast.error(describeError(error, t('common.saveFailed')), { id: 'audit-bootstrap' });
    } finally {
      setBootstrapping(false);
    }
  }

  return {
    projections,
    projectionsLoading,
    bootstrapping,
    bootstrap,
    projectionForm,
    setProjectionForm,
    rebuildForm,
    setRebuildForm,
    aggregateJson,
    toolsBusy,
    runProjectionReplay,
    runAggregateRebuild,
    loadAggregate
  };
}
