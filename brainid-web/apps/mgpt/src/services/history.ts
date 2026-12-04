import {
  HistoryApi,
  type HistoryQuery,
  type PageResultConnectorHistory,
  type PageResultLoginAppsHistory,
  type PageResultLoginHistory,
  type PageResultSynchronizerHistory,
  type PageResultSystemLog
} from '@brainid/api-client';
import { unwrap } from '@brainid/authentication';

import { authClient } from '../utils/client';

const historyApi = new HistoryApi(undefined, '', authClient.http);

export async function fetchLoginHistory(query: HistoryQuery): Promise<PageResultLoginHistory> {
  return unwrap((await historyApi.getHistorysLoginHistoryFetch({ query, currentUser: {} })).data);
}

export async function fetchLoginAppsHistory(
  query: HistoryQuery
): Promise<PageResultLoginAppsHistory> {
  return unwrap(
    (await historyApi.getHistorysLoginAppsHistoryFetch({ query, currentUser: {} })).data
  );
}

export async function fetchSynchronizerHistory(
  query: HistoryQuery
): Promise<PageResultSynchronizerHistory> {
  return unwrap(
    (await historyApi.getHistorysSynchronizerHistoryFetch({ query, currentUser: {} })).data
  );
}

export async function fetchConnectorHistory(
  query: HistoryQuery
): Promise<PageResultConnectorHistory> {
  return unwrap(
    (await historyApi.getHistorysConnectorHistoryFetch({ query, currentUser: {} })).data
  );
}

export async function fetchSystemLogs(query: HistoryQuery): Promise<PageResultSystemLog> {
  return unwrap((await historyApi.getHistorysSystemLogsFetch({ query, currentUser: {} })).data);
}
