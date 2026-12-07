import {
  apiDelete,
  apiGet,
  apiPost,
  apiPut,
  optionalNumber,
  optionalString,
  toPage,
  unwrapPayload,
  type ApiPage
} from './http';

export interface Invitation {
  id: string;
  email: string;
  orgId: string;
  orgName?: string;
  status: string;
  expires?: string;
  invitedBy?: string;
  createdDate?: string;
  acceptedDate?: string;
}

export interface InvitationCreated extends Invitation {
  token?: string;
}

export interface InvitationValues {
  email: string;
  orgId: string;
  ttlHours?: number;
}

export interface LifecycleAccount {
  id: string;
  userId: string;
  username: string;
  displayName?: string;
  appId: string;
  appName?: string;
  relatedUsername?: string;
  relatedPassword?: string;
  createType?: string;
  strategyId?: string;
  strategyName?: string;
  status?: number;
  instId?: string;
  instName?: string;
}

export interface AccountValues {
  userId?: string;
  username?: string;
  displayName?: string;
  appId?: string;
  relatedUsername?: string;
  relatedPassword?: string;
  createType?: string;
  strategyId?: string;
  status?: number;
}

export async function fetchInvitations(
  page = 1,
  size = 20,
  filter: { status?: string; email?: string } = {}
): Promise<ApiPage<Invitation>> {
  return toPage<Invitation>(await apiGet<unknown>('/invitations', { page, size, ...filter }));
}

export async function createInvitation(request: InvitationValues): Promise<InvitationCreated> {
  return unwrapPayload<InvitationCreated>(await apiPost<unknown>('/invitations', request));
}

export async function revokeInvitation(id: string): Promise<void> {
  await apiDelete<unknown>(`/invitations/${encodeURIComponent(id)}`);
}

export async function fetchAccounts(
  page = 1,
  size = 20,
  filter: { userId?: string; username?: string; appId?: string } = {}
): Promise<ApiPage<LifecycleAccount>> {
  return toPage<LifecycleAccount>(
    await apiGet<unknown>('/accounts/fetch', { page, size, ...filter })
  );
}

export async function createAccount(request: AccountValues): Promise<void> {
  await apiPost<unknown>('/accounts/add', request);
}

export async function updateAccount(request: AccountValues & { id: string }): Promise<void> {
  await apiPut<unknown>('/accounts/update', request);
}

export async function updateAccountStatus(id: string, status: number): Promise<void> {
  await apiPost<unknown>('/accounts/updateStatus', undefined, { id, status });
}

export async function deleteAccounts(ids: string[]): Promise<void> {
  await apiDelete<unknown>('/accounts/delete', { ids });
}

export function accountValues(values: Record<string, unknown>): AccountValues {
  return {
    userId: optionalString(values.userId),
    username: optionalString(values.username),
    displayName: optionalString(values.displayName),
    appId: optionalString(values.appId),
    relatedUsername: optionalString(values.relatedUsername),
    relatedPassword: optionalString(values.relatedPassword),
    createType: optionalString(values.createType),
    strategyId: optionalString(values.strategyId),
    status: optionalNumber(values.status)
  };
}
