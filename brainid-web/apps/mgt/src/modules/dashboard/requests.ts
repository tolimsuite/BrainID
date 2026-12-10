import { apiClient } from '@brainid/api-client';
import type {
  AppVisitRankResult,
  AuthnHotProviderResult,
  AuthnQuantityResult,
  AuthnZoneResult,
  OverviewResult
} from '@brainid/api-client';

export interface TimeRangeQuery {
  startTime: string;
  endTime: string;
}

export async function fetchOverview(): Promise<OverviewResult | undefined> {
  const { data } = await apiClient.statistics.mgtAnalysisOverview();
  return data.success ? data.result : undefined;
}

export async function fetchAuthnQuantity(
  range: TimeRangeQuery
): Promise<AuthnQuantityResult[]> {
  const { data } = await apiClient.statistics.mgtAnalysisAuthnQuantity({
    query: range
  });
  return data.success ? (data.result ?? []) : [];
}

export async function fetchAuthnHotProvider(
  range: TimeRangeQuery
): Promise<AuthnHotProviderResult[]> {
  const { data } = await apiClient.statistics.mgtAnalysisAuthnHotProvider({
    query: range
  });
  return data.success ? (data.result ?? []) : [];
}

export async function fetchAuthnZone(range: TimeRangeQuery): Promise<AuthnZoneResult[]> {
  const { data } = await apiClient.statistics.mgtAnalysisAuthnZone({
    query: range
  });
  return data.success ? (data.result ?? []) : [];
}

export async function fetchAppVisitRank(
  range: TimeRangeQuery
): Promise<AppVisitRankResult[]> {
  const { data } = await apiClient.statistics.mgtAnalysisAppVisitRank({
    query: range
  });
  return data.success ? (data.result ?? []) : [];
}
