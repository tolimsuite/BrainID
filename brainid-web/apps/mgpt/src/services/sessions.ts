import {
  SessionsApi,
  type PageResultHistoryLoginView,
  type SessionQuery
} from '@brainid/api-client';
import { unwrap } from '@brainid/authentication';

import { authClient } from '../utils/client';

const sessionsApi = new SessionsApi(undefined, '', authClient.http);

export async function fetchSessions(query: SessionQuery): Promise<PageResultHistoryLoginView> {
  return unwrap((await sessionsApi.getAccessSessionFetchEndpoint({ query, currentUser: {} })).data);
}

export async function terminateSessions(ids: string): Promise<void> {
  unwrap(
    (
      await sessionsApi.postAccessSessionTerminateEndpoint({
        ids,
        currentUser: {}
      })
    ).data
  );
}
