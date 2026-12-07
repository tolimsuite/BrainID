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

export interface AccessReview {
  id: string;
  name: string;
  status: string;
  dueDate?: string;
  createdBy?: string;
  createdDate?: string;
  closedDate?: string;
}

export interface AccessReviewItem {
  id: string;
  userId: string;
  username: string;
  displayName: string;
  roleId: string;
  roleName: string;
  decision: string;
  reviewer?: string;
  decidedDate?: string;
  detail?: string;
}

export interface AccessReviewCreate {
  name: string;
  dueDate?: string;
  appId: string;
  roleIds: string[];
}

export interface SodRule {
  id: string;
  name: string;
  roleA: string;
  roleB: string;
  severity: string;
  status: number;
  createdBy?: string;
  createdDate?: string;
}

export interface SodRuleValues {
  name?: string;
  roleA?: string;
  roleB?: string;
  severity?: string;
  status?: number;
}

export interface SodViolation {
  ruleId: string;
  ruleName: string;
  severity: string;
  userId: string;
  username: string;
  displayName: string;
  roleA: string;
  roleB: string;
}

export async function fetchAccessReviews(page = 1, size = 20): Promise<ApiPage<AccessReview>> {
  return toPage<AccessReview>(await apiGet<unknown>('/governance/reviews', { page, size }));
}

export async function createAccessReview(request: AccessReviewCreate): Promise<AccessReview> {
  return unwrapPayload<AccessReview>(await apiPost<unknown>('/governance/reviews', request));
}

export async function fetchAccessReviewItems(
  id: string,
  page = 1,
  size = 50
): Promise<ApiPage<AccessReviewItem>> {
  return toPage<AccessReviewItem>(
    await apiGet<unknown>(`/governance/reviews/${encodeURIComponent(id)}/items`, { page, size })
  );
}

export async function decideAccessReviewItem(
  reviewId: string,
  itemId: string,
  decision: 'APPROVE' | 'REVOKE'
): Promise<AccessReviewItem> {
  return unwrapPayload<AccessReviewItem>(
    await apiPost<unknown>(
      `/governance/reviews/${encodeURIComponent(reviewId)}/items/${encodeURIComponent(itemId)}/decision`,
      { decision }
    )
  );
}

export async function closeAccessReview(id: string): Promise<AccessReview> {
  return unwrapPayload<AccessReview>(
    await apiPost<unknown>(`/governance/reviews/${encodeURIComponent(id)}/close`)
  );
}

export const sodRules = createCrudService<SodRule, SodRuleValues>('/governance/sod-rules');

export async function fetchSodViolations(page = 1, size = 20): Promise<ApiPage<SodViolation>> {
  return toPage<SodViolation>(
    await apiGet<unknown>('/governance/sod-rules/violations', { page, size })
  );
}

export async function deleteSodRule(id: string): Promise<void> {
  await apiDelete<unknown>(`/governance/sod-rules/${encodeURIComponent(id)}`);
}

export async function updateSodRule(id: string, request: SodRuleValues): Promise<SodRule> {
  return unwrapPayload<SodRule>(
    await apiPut<unknown>(`/governance/sod-rules/${encodeURIComponent(id)}`, request)
  );
}
