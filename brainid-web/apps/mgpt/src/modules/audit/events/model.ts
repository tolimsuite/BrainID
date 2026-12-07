export const AUDIT_TABS = ['events', 'webhooks', 'eventsourcing'] as const;

export type ReplayFormState = {
  eventIds: string;
  from: string;
  to: string;
  eventType: string;
};

export function emptyReplayForm(): ReplayFormState {
  return { eventIds: '', from: '', to: '', eventType: '' };
}

export type ProjectionFormState = {
  projector: string;
  fromPosition: string;
  maxEvents: string;
  dryRun: boolean;
};

export function emptyProjectionForm(): ProjectionFormState {
  return { projector: '', fromPosition: '', maxEvents: '100', dryRun: true };
}

export type RebuildFormState = {
  aggregateType: string;
  aggregateId: string;
  projector: string;
  dryRun: boolean;
};

export function emptyRebuildForm(): RebuildFormState {
  return { aggregateType: '', aggregateId: '', projector: '', dryRun: true };
}
