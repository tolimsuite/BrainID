import {
  apiGet,
  createCrudService,
  optionalString,
  toPage,
  unwrapPayload,
  type ApiPage
} from './http';

export interface IpRule {
  id: string;
  name: string;
  ruleType: string;
  cidr: string;
  status: number;
  description?: string;
  createdBy?: string;
  createdDate?: string;
}

export interface RateLimit {
  id: string;
  name: string;
  scope: string;
  limitCount: number;
  windowSeconds: number;
  status: number;
  createdBy?: string;
  createdDate?: string;
}

export interface Quota {
  id: string;
  quotaKey: string;
  maxValue: number;
  status: number;
  createdBy?: string;
  createdDate?: string;
}

export interface LoginRisk {
  id: string;
  userId: string;
  username: string;
  ip: string;
  score: number;
  level: string;
  factors: string[];
  createdDate?: string;
}

export interface RiskSummary {
  days: number;
  total: number;
  levels: Array<{ level: string; count: number }>;
  topFactors: Array<{ factor: string; count: number }>;
}

export interface RiskRuleValues {
  name?: string;
  ruleType?: string;
  cidr?: string;
  status?: number;
  description?: string;
}

export interface RateLimitValues {
  name?: string;
  scope?: string;
  limitCount?: number;
  windowSeconds?: number;
  status?: number;
}

export interface QuotaValues {
  quotaKey?: string;
  maxValue?: number;
  status?: number;
}

export const ipRules = createCrudService<IpRule, RiskRuleValues>('/config/ip-rules');
export const rateLimits = createCrudService<RateLimit, RateLimitValues>('/config/rate-limits');
export const quotas = createCrudService<Quota, QuotaValues>('/config/quotas');

export async function fetchRiskSummary(): Promise<RiskSummary> {
  return unwrapPayload<RiskSummary>(await apiGet<unknown>('/dashboard/risk-summary'));
}

export async function fetchLoginRisks(
  page = 1,
  size = 20,
  filter: { userId?: string; level?: string; from?: string; to?: string } = {}
): Promise<ApiPage<LoginRisk>> {
  return toPage<LoginRisk>(await apiGet<unknown>('/historys/loginRisk', { page, size, ...filter }));
}

export function ipRuleRequest(values: Record<string, unknown>): RiskRuleValues {
  return {
    name: optionalString(values.name),
    ruleType: optionalString(values.ruleType),
    cidr: optionalString(values.cidr),
    status: values.status === undefined ? undefined : Number(values.status),
    description: optionalString(values.description)
  };
}

export function rateLimitRequest(values: Record<string, unknown>): RateLimitValues {
  return {
    name: optionalString(values.name),
    scope: optionalString(values.scope),
    limitCount: values.limitCount === undefined ? undefined : Number(values.limitCount),
    windowSeconds: values.windowSeconds === undefined ? undefined : Number(values.windowSeconds),
    status: values.status === undefined ? undefined : Number(values.status)
  };
}

export function quotaRequest(values: Record<string, unknown>): QuotaValues {
  return {
    quotaKey: optionalString(values.quotaKey),
    maxValue: values.maxValue === undefined ? undefined : Number(values.maxValue),
    status: values.status === undefined ? undefined : Number(values.status)
  };
}
