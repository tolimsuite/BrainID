import { apiDelete, apiGet, apiPost, apiPut, toPage, unwrapPayload, type ApiPage } from './http';

export type QuickActionType = 'INTERNAL' | 'EXTERNAL';

export interface QuickAction {
  id: string;
  label: string;
  description?: string;
  icon?: string;
  target: string;
  type: QuickActionType;
  sortIndex: number;
  createdBy?: string;
  createdDate?: string;
  modifiedBy?: string;
  modifiedDate?: string;
}

export interface QuickActionInput {
  label: string;
  description?: string;
  icon?: string;
  target: string;
  type: QuickActionType;
  sortIndex?: number;
}

export async function fetchQuickActions(page = 1, size = 100): Promise<ApiPage<QuickAction>> {
  return toPage<QuickAction>(await apiGet<unknown>('/quick-actions', { page, size }));
}

export async function createQuickAction(input: QuickActionInput): Promise<QuickAction> {
  return unwrapPayload<QuickAction>(await apiPost<unknown>('/quick-actions', input));
}

export async function updateQuickAction(id: string, input: QuickActionInput): Promise<QuickAction> {
  return unwrapPayload<QuickAction>(
    await apiPut<unknown>(`/quick-actions/${encodeURIComponent(id)}`, input)
  );
}

export async function deleteQuickAction(id: string): Promise<void> {
  await apiDelete<unknown>(`/quick-actions/${encodeURIComponent(id)}`);
}
