import type { PrivacyRequest } from '../../utils/uc-api';

export const PRIVACY_PAGE_SIZE = 20;

export type PrivacyTypeFilter = 'ALL' | 'EXPORT' | 'DELETE';

export type PrivacyStatusFilter = 'ALL' | 'PENDING' | 'COMPLETED';

export type PrivacyFilters = {
  type: PrivacyTypeFilter;
  status: PrivacyStatusFilter;
};

export const emptyPrivacyFilters: PrivacyFilters = { type: 'ALL', status: 'ALL' };

type PrivacyStatusTone = 'success' | 'warning';

export function requestTypeKey(request: PrivacyRequest): string {
  return request.type === 'DELETE' ? 'privacy.typeDelete' : 'privacy.typeExport';
}

export function requestStatusMeta(status: string | undefined): {
  tone: PrivacyStatusTone;
  labelKey: string;
} {
  return status === 'COMPLETED'
    ? { tone: 'success', labelKey: 'privacy.statusCompleted' }
    : { tone: 'warning', labelKey: 'privacy.statusPending' };
}
