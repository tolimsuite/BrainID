import {
  apiDelete,
  apiGet,
  apiPost,
  apiPut,
  createCrudService,
  toPage,
  unwrapPayload,
  type ApiPage
} from './http';

export interface AuditEvent {
  id: string;
  instId: string;
  orgId?: string;
  actorId?: string;
  actorName?: string;
  eventType: string;
  aggregate: string;
  aggregateId: string;
  payload?: string;
  previousHash?: string;
  hash?: string;
  occurredDate?: string;
}

export interface EventDelivery {
  id: string;
  subscriptionId: string;
  eventId: string;
  status: string;
  attempts: number;
  lastError?: string;
  nextAttempt?: string;
  createdDate?: string;
  deliveredDate?: string;
}

export interface EventReplayRequest {
  eventIds?: string[];
  from?: string;
  to?: string;
  eventType?: string;
}

export interface VerifyResult {
  valid: boolean;
  checked: number;
  firstBrokenId?: string;
  firstBrokenSeq?: number;
  expectedHash?: string;
  actualHash?: string;
  expectedPreviousHash?: string;
  actualPreviousHash?: string;
}

export interface Webhook {
  id: string;
  name: string;
  url: string;
  eventTypes: string[];
  status: number;
  createdBy?: string;
  createdDate?: string;
}

export interface WebhookValues {
  name?: string;
  url?: string;
  secret?: string;
  eventTypes?: string[];
  status?: number;
}

export interface WebhookTestResult {
  delivered: boolean;
  statusCode: number;
  error?: string;
}

export interface EventsourcingEvent {
  id: string;
  seq: number;
  instId: string;
  aggregateType: string;
  aggregateId: string;
  aggregateVersion: number;
  eventType: string;
  payload?: string;
  metadata?: string;
  actorId?: string;
  actorName?: string;
  occurredDate?: string;
}

export interface ProjectionStatus {
  name: string;
  position: number;
  lag: number;
}

export async function fetchAuditEvents(
  page = 1,
  size = 20,
  filter: { eventType?: string; aggregate?: string; from?: string; to?: string } = {}
): Promise<ApiPage<AuditEvent>> {
  return toPage<AuditEvent>(await apiGet<unknown>('/events', { page, size, ...filter }));
}

export async function fetchAuditEvent(id: string): Promise<AuditEvent> {
  return unwrapPayload<AuditEvent>(await apiGet<unknown>(`/events/${encodeURIComponent(id)}`));
}

export async function fetchEventDeliveries(
  id: string,
  page = 1,
  size = 20
): Promise<ApiPage<EventDelivery>> {
  return toPage<EventDelivery>(
    await apiGet<unknown>(`/events/${encodeURIComponent(id)}/deliveries`, { page, size })
  );
}

export async function replayEvents(request: EventReplayRequest): Promise<{ enqueued: number }> {
  return unwrapPayload<{ enqueued: number }>(await apiPost<unknown>('/events/replay', request));
}

export async function verifyEventChain(): Promise<VerifyResult> {
  return unwrapPayload<VerifyResult>(await apiGet<unknown>('/events/verify-chain'));
}

export const webhooks = createCrudService<Webhook, WebhookValues>('/events/webhooks');

export async function testWebhook(id: string): Promise<WebhookTestResult> {
  return unwrapPayload<WebhookTestResult>(
    await apiPost<unknown>(`/events/webhooks/${encodeURIComponent(id)}/test`)
  );
}

export async function fetchEventsourcingEvents(
  page = 1,
  size = 20,
  filter: { instId?: string; aggregateType?: string; aggregateId?: string; eventType?: string } = {}
): Promise<ApiPage<EventsourcingEvent>> {
  return toPage<EventsourcingEvent>(
    await apiGet<unknown>('/eventsourcing/events', { page, size, ...filter })
  );
}

export async function fetchProjections(): Promise<ProjectionStatus[]> {
  const payload = unwrapPayload<{ projections: ProjectionStatus[] }>(
    await apiGet<unknown>('/eventsourcing/projections')
  );
  return payload?.projections ?? [];
}

export async function bootstrapEventStore(): Promise<{
  users: number;
  organizations: number;
  groups: number;
  policies: number;
}> {
  return unwrapPayload<{
    users: number;
    organizations: number;
    groups: number;
    policies: number;
  }>(await apiPost<unknown>('/eventsourcing/bootstrap'));
}

export async function replayProjection(
  name: string,
  request: { fromPosition?: number; dryRun?: boolean; maxEvents?: number; instId?: string }
): Promise<unknown> {
  return unwrapPayload(
    await apiPost<unknown>(`/eventsourcing/projections/${encodeURIComponent(name)}/replay`, request)
  );
}

export async function rebuildAggregate(
  aggregateType: string,
  aggregateId: string,
  request: { projector: string; dryRun?: boolean }
): Promise<unknown> {
  return unwrapPayload(
    await apiPost<unknown>(
      `/eventsourcing/aggregates/${encodeURIComponent(aggregateType)}/${encodeURIComponent(aggregateId)}/rebuild`,
      request
    )
  );
}

export async function fetchAggregateEvents(
  aggregateType: string,
  aggregateId: string
): Promise<EventsourcingEvent[]> {
  const payload = unwrapPayload<{ events: EventsourcingEvent[] }>(
    await apiGet<unknown>(
      `/eventsourcing/aggregates/${encodeURIComponent(aggregateType)}/${encodeURIComponent(aggregateId)}/events`
    )
  );
  return payload?.events ?? [];
}

export async function fetchAggregateState(
  aggregateType: string,
  aggregateId: string
): Promise<unknown> {
  return unwrapPayload(
    await apiGet<unknown>(
      `/eventsourcing/aggregates/${encodeURIComponent(aggregateType)}/${encodeURIComponent(aggregateId)}/state`
    )
  );
}

export async function deleteWebhook(id: string): Promise<void> {
  await apiDelete<unknown>(`/events/webhooks/${encodeURIComponent(id)}`);
}

export async function updateWebhook(id: string, request: WebhookValues): Promise<Webhook> {
  return unwrapPayload<Webhook>(
    await apiPut<unknown>(`/events/webhooks/${encodeURIComponent(id)}`, request)
  );
}
