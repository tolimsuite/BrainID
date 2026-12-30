import type { GetAppListResult } from '@brainid/api-client';

export type AppAuthorizationType = 'authorization' | 'all_access' | 'approval';

export type AppAccessStatus = 'authorized' | 'pending' | 'rejected' | 'apply';

export type AppLoginState = 'all' | 'logged_in' | 'never_logged_in';

export const APP_LOGIN_STATES: readonly AppLoginState[] = [
  'all',
  'logged_in',
  'never_logged_in'
];

export interface UcAppListItem
  extends Omit<
    GetAppListResult,
    | 'authorizationType'
    | 'accessStatus'
    | 'requestId'
    | 'requestReason'
    | 'reviewRemark'
    | 'reviewedTime'
  > {
  authorizationType?: AppAuthorizationType;
  accessStatus?: AppAccessStatus;
  requestId?: string;
  requestReason?: string;
  reviewRemark?: string;
  reviewedTime?: string;
  loginCount?: number;
}

export interface AppAccessRequestResult {
  id?: string;
  appId?: string;
  status?: string;
  reason?: string;
  reviewRemark?: string;
  reviewedTime?: string;
  createTime?: string;
}

export const APP_PAGE_SIZE = 12;

const ACCESS_STATUSES: readonly AppAccessStatus[] = [
  'authorized',
  'pending',
  'rejected',
  'apply'
];

const AUTHORIZATION_TYPES: readonly AppAuthorizationType[] = [
  'authorization',
  'all_access',
  'approval'
];

export function resolveAccessStatus(app: UcAppListItem): AppAccessStatus {
  if (app.accessStatus && ACCESS_STATUSES.includes(app.accessStatus)) {
    return app.accessStatus;
  }
  if (app.authorizationType === 'all_access') {
    return 'authorized';
  }
  return 'apply';
}

export function resolveAuthorizationType(app: UcAppListItem): AppAuthorizationType | undefined {
  if (app.authorizationType && AUTHORIZATION_TYPES.includes(app.authorizationType)) {
    return app.authorizationType;
  }
  return undefined;
}

export function statusTagColor(status: AppAccessStatus): string {
  switch (status) {
    case 'authorized':
      return 'success';
    case 'pending':
      return 'processing';
    case 'rejected':
      return 'error';
    default:
      return 'default';
  }
}

export function appDisplayName(app: UcAppListItem): string {
  return app.name?.trim() || app.code?.trim() || '';
}

export function appInitial(app: UcAppListItem): string {
  const name = appDisplayName(app);
  return Array.from(name)[0]?.toUpperCase() ?? '-';
}

export function formatReviewedTime(value: string | undefined, locale: string): string | undefined {
  if (!value) {
    return undefined;
  }
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) {
    return value;
  }
  try {
    return new Intl.DateTimeFormat(locale, {
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit'
    }).format(date);
  } catch {
    return value;
  }
}
