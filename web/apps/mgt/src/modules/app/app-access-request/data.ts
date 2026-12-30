import type { AppAccessRequestResult } from '@brainid/api-client';

export type AppAccessRequestRow = AppAccessRequestResult;

export type AppAccessRequestStatus = NonNullable<AppAccessRequestResult['status']>;

export type ReviewMode = 'approve' | 'reject';

export interface AppAccessRequestReviewFormValues {
  remark?: string;
}

export function normalizeReviewRemark(remark?: string): string | undefined {
  const trimmed = remark?.trim();
  return trimmed ? trimmed : undefined;
}
